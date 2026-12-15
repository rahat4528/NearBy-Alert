-- NearBy Alert (DestinationAlarm) — Crowd-Sourced Dhaka Bus Stops Schema & RLS
-- Requires: Supabase Postgres with PostGIS + pg_trgm enabled.

CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS postgis WITH SCHEMA extensions;
CREATE EXTENSION IF NOT EXISTS pg_trgm WITH SCHEMA extensions;

-- ---------------------------------------------------------------------------
-- 1. Configurable Moderation & Rate-Limit Parameters
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.stop_moderation_config (
    id SMALLINT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    approval_threshold INT NOT NULL DEFAULT 3 CHECK (approval_threshold >= 1),
    hide_report_threshold INT NOT NULL DEFAULT 3 CHECK (hide_report_threshold >= 1),
    duplicate_radius_meters DOUBLE PRECISION NOT NULL DEFAULT 150.0 CHECK (duplicate_radius_meters > 0),
    duplicate_similarity_threshold REAL NOT NULL DEFAULT 0.55 CHECK (duplicate_similarity_threshold BETWEEN 0.1 AND 1.0),
    max_submissions_per_hour INT NOT NULL DEFAULT 5 CHECK (max_submissions_per_hour >= 1),
    max_actions_per_hour INT NOT NULL DEFAULT 30 CHECK (max_actions_per_hour >= 1),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO public.stop_moderation_config (id)
VALUES (1)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 2. Core Spatial Tables
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.stops (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name_bn TEXT NOT NULL CHECK (char_length(trim(name_bn)) BETWEEN 1 AND 120),
    name_en TEXT NOT NULL CHECK (char_length(trim(name_en)) BETWEEN 1 AND 120),
    geom extensions.geography(Point, 4326) NOT NULL,
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'approved', 'hidden')),
    submitted_by UUID NOT NULL DEFAULT auth.uid(),
    confirm_count INT NOT NULL DEFAULT 0 CHECK (confirm_count >= 0),
    report_count INT NOT NULL DEFAULT 0 CHECK (report_count >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Spatial GIST indexes (geography meters + geometry bounding box) & incremental sync index
CREATE INDEX IF NOT EXISTS idx_stops_geom_geog
    ON public.stops USING GIST (geom);

CREATE INDEX IF NOT EXISTS idx_stops_geom_geom
    ON public.stops USING GIST ((geom::extensions.geometry));

CREATE INDEX IF NOT EXISTS idx_stops_status_updated
    ON public.stops (status, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_stops_submitted_recent
    ON public.stops (submitted_by, created_at DESC);

-- Trigger-maintained name trigram index for fast fuzzy duplicate detection
CREATE INDEX IF NOT EXISTS idx_stops_name_en_trgm
    ON public.stops USING GIN (name_en extensions.gin_trgm_ops);

CREATE INDEX IF NOT EXISTS idx_stops_name_bn_trgm
    ON public.stops USING GIN (name_bn extensions.gin_trgm_ops);

CREATE TABLE IF NOT EXISTS public.stop_confirmations (
    stop_id UUID NOT NULL REFERENCES public.stops(id) ON DELETE CASCADE,
    user_id UUID NOT NULL DEFAULT auth.uid(),
    vote SMALLINT NOT NULL CHECK (vote IN (1, -1)),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (stop_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_stop_confirmations_user_recent
    ON public.stop_confirmations (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    stop_id UUID NOT NULL REFERENCES public.stops(id) ON DELETE CASCADE,
    user_id UUID NOT NULL DEFAULT auth.uid(),
    reason TEXT NOT NULL CHECK (
        reason IN ('duplicate', 'wrong_location', 'wrong_name', 'does_not_exist', 'spam')
    ),
    details TEXT NOT NULL DEFAULT '' CHECK (char_length(details) <= 300),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (stop_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_reports_user_recent
    ON public.reports (user_id, created_at DESC);

-- ---------------------------------------------------------------------------
-- 3. Row Level Security (RLS)
-- ---------------------------------------------------------------------------
ALTER TABLE public.stop_moderation_config ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.stops ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.stop_confirmations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reports ENABLE ROW LEVEL SECURITY;

-- Anyone (even anon role before sign-in) may read moderation thresholds metadata
DROP POLICY IF EXISTS config_select_all ON public.stop_moderation_config;
CREATE POLICY config_select_all
    ON public.stop_moderation_config
    FOR SELECT
    USING (true);

-- Anyone can read approved stops; authenticated anonymous users may also see pending stops
-- (needed so nearby users can verify & confirm newly suggested stops) and their own pending stops.
-- 'hidden' stops are excluded from client reads.
DROP POLICY IF EXISTS stops_select_public_and_pending ON public.stops;
CREATE POLICY stops_select_public_and_pending
    ON public.stops
    FOR SELECT
    USING (
        status = 'approved'
        OR (
            auth.uid() IS NOT NULL
            AND status = 'pending'
        )
    );

-- Only authenticated anonymous users can insert a stop under their own auth.uid() with initial pending state.
DROP POLICY IF EXISTS stops_insert_authenticated_anon ON public.stops;
CREATE POLICY stops_insert_authenticated_anon
    ON public.stops
    FOR INSERT
    TO authenticated
    WITH CHECK (
        auth.uid() IS NOT NULL
        AND submitted_by = auth.uid()
        AND status = 'pending'
    );

-- Users may NOT edit or hijack others' stops; only the original author can refine names while still pending.
DROP POLICY IF EXISTS stops_update_own_pending ON public.stops;
CREATE POLICY stops_update_own_pending
    ON public.stops
    FOR UPDATE
    TO authenticated
    USING (
        submitted_by = auth.uid()
        AND status = 'pending'
    )
    WITH CHECK (
        submitted_by = auth.uid()
        AND status = 'pending'
    );

-- Confirmations: users can view their own votes; insert/update/delete strictly for their own user_id.
DROP POLICY IF EXISTS confirmations_select_own ON public.stop_confirmations;
CREATE POLICY confirmations_select_own
    ON public.stop_confirmations
    FOR SELECT
    TO authenticated
    USING (user_id = auth.uid());

DROP POLICY IF EXISTS confirmations_insert_own ON public.stop_confirmations;
CREATE POLICY confirmations_insert_own
    ON public.stop_confirmations
    FOR INSERT
    TO authenticated
    WITH CHECK (
        auth.uid() IS NOT NULL
        AND user_id = auth.uid()
    );

DROP POLICY IF EXISTS confirmations_update_own ON public.stop_confirmations;
CREATE POLICY confirmations_update_own
    ON public.stop_confirmations
    FOR UPDATE
    TO authenticated
    USING (user_id = auth.uid())
    WITH CHECK (user_id = auth.uid());

DROP POLICY IF EXISTS confirmations_delete_own ON public.stop_confirmations;
CREATE POLICY confirmations_delete_own
    ON public.stop_confirmations
    FOR DELETE
    TO authenticated
    USING (user_id = auth.uid());

-- Reports: authenticated users may view only their own reports and insert under auth.uid().
DROP POLICY IF EXISTS reports_select_own ON public.reports;
CREATE POLICY reports_select_own
    ON public.reports
    FOR SELECT
    TO authenticated
    USING (user_id = auth.uid());

DROP POLICY IF EXISTS reports_insert_own ON public.reports;
CREATE POLICY reports_insert_own
    ON public.reports
    FOR INSERT
    TO authenticated
    WITH CHECK (
        auth.uid() IS NOT NULL
        AND user_id = auth.uid()
    );

-- ---------------------------------------------------------------------------
-- 4. Guardrail Triggers: Rate Limiting, Duplicate Detection & Auto-Moderation
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.enforce_stop_submission_rules()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    cfg public.stop_moderation_config%ROWTYPE;
    recent_count INT;
    nearby_conflict_name TEXT;
BEGIN
    SELECT * INTO cfg FROM public.stop_moderation_config WHERE id = 1;

    -- Bypass client rate-limit/dedup only when run by Postgres/service_role seed scripts (auth.uid() IS NULL)
    IF auth.uid() IS NOT NULL THEN
        SELECT COUNT(*) INTO recent_count
        FROM public.stops
        WHERE submitted_by = auth.uid()
          AND created_at >= now() - INTERVAL '1 hour';

        IF recent_count >= cfg.max_submissions_per_hour THEN
            RAISE EXCEPTION 'RATE_LIMIT_EXCEEDED: Max % stop submissions per hour allowed.', cfg.max_submissions_per_hour
                USING ERRCODE = 'P0001';
        END IF;
    END IF;

    -- Duplicate check: reject a new stop within duplicate_radius_meters of an existing non-hidden stop with similar name
    SELECT s.name_en || ' (' || s.name_bn || ')'
      INTO nearby_conflict_name
    FROM public.stops s
    WHERE s.status IN ('pending', 'approved')
      AND extensions.ST_DWithin(s.geom, NEW.geom, cfg.duplicate_radius_meters)
      AND (
          extensions.similarity(lower(s.name_en), lower(NEW.name_en)) >= cfg.duplicate_similarity_threshold
          OR extensions.similarity(s.name_bn, NEW.name_bn) >= cfg.duplicate_similarity_threshold
          OR lower(trim(s.name_en)) = lower(trim(NEW.name_en))
          OR trim(s.name_bn) = trim(NEW.name_bn)
      )
    LIMIT 1;

    IF nearby_conflict_name IS NOT NULL THEN
        RAISE EXCEPTION 'DUPLICATE_STOP: Similar stop already exists nearby: %', nearby_conflict_name
            USING ERRCODE = 'P0001';
    END IF;

    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_stops_before_insert ON public.stops;
CREATE TRIGGER trg_stops_before_insert
    BEFORE INSERT ON public.stops
    FOR EACH ROW
    EXECUTE FUNCTION public.enforce_stop_submission_rules();

CREATE OR REPLACE FUNCTION public.enforce_action_rate_limit()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    cfg public.stop_moderation_config%ROWTYPE;
    action_count INT;
BEGIN
    IF auth.uid() IS NULL THEN
        RETURN NEW;
    END IF;

    SELECT * INTO cfg FROM public.stop_moderation_config WHERE id = 1;

    SELECT
        (SELECT COUNT(*) FROM public.stop_confirmations WHERE user_id = auth.uid() AND created_at >= now() - INTERVAL '1 hour')
      + (SELECT COUNT(*) FROM public.reports WHERE user_id = auth.uid() AND created_at >= now() - INTERVAL '1 hour')
    INTO action_count;

    IF action_count >= cfg.max_actions_per_hour THEN
        RAISE EXCEPTION 'RATE_LIMIT_EXCEEDED: Too many votes/reports in the last hour.'
            USING ERRCODE = 'P0001';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_confirmations_rate_limit ON public.stop_confirmations;
CREATE TRIGGER trg_confirmations_rate_limit
    BEFORE INSERT ON public.stop_confirmations
    FOR EACH ROW
    EXECUTE FUNCTION public.enforce_action_rate_limit();

DROP TRIGGER IF EXISTS trg_reports_rate_limit ON public.reports;
CREATE TRIGGER trg_reports_rate_limit
    BEFORE INSERT ON public.reports
    FOR EACH ROW
    EXECUTE FUNCTION public.enforce_action_rate_limit();

CREATE OR REPLACE FUNCTION public.recompute_stop_confirmations()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    target_stop_id UUID;
    cfg public.stop_moderation_config%ROWTYPE;
    upvotes INT;
    total_reports INT;
BEGIN
    target_stop_id := COALESCE(NEW.stop_id, OLD.stop_id);
    SELECT * INTO cfg FROM public.stop_moderation_config WHERE id = 1;

    SELECT COUNT(*) FILTER (WHERE vote = 1)
      INTO upvotes
    FROM public.stop_confirmations
    WHERE stop_id = target_stop_id;

    SELECT report_count INTO total_reports FROM public.stops WHERE id = target_stop_id;

    UPDATE public.stops
    SET confirm_count = COALESCE(upvotes, 0),
        status = CASE
            WHEN COALESCE(total_reports, 0) >= cfg.hide_report_threshold THEN 'hidden'
            WHEN COALESCE(upvotes, 0) >= cfg.approval_threshold THEN 'approved'
            ELSE status
        END,
        updated_at = now()
    WHERE id = target_stop_id;

    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS trg_confirmations_moderate ON public.stop_confirmations;
CREATE TRIGGER trg_confirmations_moderate
    AFTER INSERT OR UPDATE OR DELETE ON public.stop_confirmations
    FOR EACH ROW
    EXECUTE FUNCTION public.recompute_stop_confirmations();

CREATE OR REPLACE FUNCTION public.recompute_stop_reports()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    target_stop_id UUID;
    cfg public.stop_moderation_config%ROWTYPE;
    reports_cnt INT;
BEGIN
    target_stop_id := COALESCE(NEW.stop_id, OLD.stop_id);
    SELECT * INTO cfg FROM public.stop_moderation_config WHERE id = 1;

    SELECT COUNT(*)
      INTO reports_cnt
    FROM public.reports
    WHERE stop_id = target_stop_id;

    UPDATE public.stops
    SET report_count = COALESCE(reports_cnt, 0),
        status = CASE
            WHEN COALESCE(reports_cnt, 0) >= cfg.hide_report_threshold THEN 'hidden'
            ELSE status
        END,
        updated_at = now()
    WHERE id = target_stop_id;

    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS trg_reports_moderate ON public.reports;
CREATE TRIGGER trg_reports_moderate
    AFTER INSERT OR DELETE ON public.reports
    FOR EACH ROW
    EXECUTE FUNCTION public.recompute_stop_reports();

-- ---------------------------------------------------------------------------
-- 5. Spatial & Contribution RPC Functions (PostgREST friendly)
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.stops_in_bbox(
    min_lng DOUBLE PRECISION,
    min_lat DOUBLE PRECISION,
    max_lng DOUBLE PRECISION,
    max_lat DOUBLE PRECISION,
    since_updated_at TIMESTAMPTZ DEFAULT NULL,
    include_pending BOOLEAN DEFAULT FALSE
)
RETURNS TABLE (
    id UUID,
    name_bn TEXT,
    name_en TEXT,
    lat DOUBLE PRECISION,
    lng DOUBLE PRECISION,
    status TEXT,
    confirm_count INT,
    report_count INT,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
)
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = public, extensions
AS $$
    SELECT
        s.id,
        s.name_bn,
        s.name_en,
        extensions.ST_Y(s.geom::extensions.geometry) AS lat,
        extensions.ST_X(s.geom::extensions.geometry) AS lng,
        s.status,
        s.confirm_count,
        s.report_count,
        s.created_at,
        s.updated_at
    FROM public.stops s
    WHERE extensions.ST_Intersects(
        s.geom::extensions.geometry,
        extensions.ST_MakeEnvelope(min_lng, min_lat, max_lng, max_lat, 4326)
    )
      AND (since_updated_at IS NULL OR s.updated_at >= since_updated_at)
      AND (
          s.status = 'approved'
          OR (include_pending AND auth.uid() IS NOT NULL AND s.status = 'pending')
      )
    ORDER BY s.updated_at ASC
    LIMIT 500;
$$;

CREATE OR REPLACE FUNCTION public.stops_near_point(
    target_lat DOUBLE PRECISION,
    target_lng DOUBLE PRECISION,
    radius_meters DOUBLE PRECISION DEFAULT 2000.0,
    limit_count INT DEFAULT 50,
    include_pending BOOLEAN DEFAULT TRUE
)
RETURNS TABLE (
    id UUID,
    name_bn TEXT,
    name_en TEXT,
    lat DOUBLE PRECISION,
    lng DOUBLE PRECISION,
    status TEXT,
    confirm_count INT,
    report_count INT,
    distance_meters DOUBLE PRECISION,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
)
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = public, extensions
AS $$
    SELECT
        s.id,
        s.name_bn,
        s.name_en,
        extensions.ST_Y(s.geom::extensions.geometry) AS lat,
        extensions.ST_X(s.geom::extensions.geometry) AS lng,
        s.status,
        s.confirm_count,
        s.report_count,
        extensions.ST_Distance(
            s.geom,
            extensions.ST_SetSRID(extensions.ST_MakePoint(target_lng, target_lat), 4326)::extensions.geography
        ) AS distance_meters,
        s.created_at,
        s.updated_at
    FROM public.stops s
    WHERE extensions.ST_DWithin(
        s.geom,
        extensions.ST_SetSRID(extensions.ST_MakePoint(target_lng, target_lat), 4326)::extensions.geography,
        GREATEST(radius_meters, 50.0)
    )
      AND (
          s.status = 'approved'
          OR (include_pending AND auth.uid() IS NOT NULL AND s.status = 'pending')
      )
    ORDER BY distance_meters ASC
    LIMIT LEAST(GREATEST(limit_count, 1), 200);
$$;

CREATE OR REPLACE FUNCTION public.submit_community_stop(
    p_name_bn TEXT,
    p_name_en TEXT,
    p_lat DOUBLE PRECISION,
    p_lng DOUBLE PRECISION
)
RETURNS TABLE (
    id UUID,
    name_bn TEXT,
    name_en TEXT,
    lat DOUBLE PRECISION,
    lng DOUBLE PRECISION,
    status TEXT,
    confirm_count INT,
    report_count INT,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ
)
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = public, extensions
AS $$
DECLARE
    inserted_row public.stops%ROWTYPE;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'AUTH_REQUIRED: Anonymous authentication required before submitting.'
            USING ERRCODE = '42501';
    END IF;

    INSERT INTO public.stops (name_bn, name_en, geom, status, submitted_by)
    VALUES (
        trim(p_name_bn),
        trim(p_name_en),
        extensions.ST_SetSRID(extensions.ST_MakePoint(p_lng, p_lat), 4326)::extensions.geography,
        'pending',
        auth.uid()
    )
    RETURNING * INTO inserted_row;

    -- Auto-record the submitter's initial confirmation (+1 vote counts as confirmation #1)
    INSERT INTO public.stop_confirmations (stop_id, user_id, vote)
    VALUES (inserted_row.id, auth.uid(), 1)
    ON CONFLICT (stop_id, user_id) DO NOTHING;

    SELECT * INTO inserted_row FROM public.stops WHERE stops.id = inserted_row.id;

    RETURN QUERY
    SELECT
        inserted_row.id,
        inserted_row.name_bn,
        inserted_row.name_en,
        extensions.ST_Y(inserted_row.geom::extensions.geometry),
        extensions.ST_X(inserted_row.geom::extensions.geometry),
        inserted_row.status,
        inserted_row.confirm_count,
        inserted_row.report_count,
        inserted_row.created_at,
        inserted_row.updated_at;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_my_contribution_stats()
RETURNS TABLE (
    stops_submitted INT,
    confirmations_cast INT,
    reports_filed INT
)
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = public
AS $$
    SELECT
        (SELECT COUNT(*)::INT FROM public.stops WHERE submitted_by = auth.uid()) AS stops_submitted,
        (SELECT COUNT(*)::INT FROM public.stop_confirmations WHERE user_id = auth.uid()) AS confirmations_cast,
        (SELECT COUNT(*)::INT FROM public.reports WHERE user_id = auth.uid()) AS reports_filed;
$$;
