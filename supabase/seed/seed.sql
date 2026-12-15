-- Starter seed dataset for Dhaka major bus stops (pre-approved).
-- Safe to re-run: deduplicated via the trigger or exact-name check.

WITH system_actor AS (
    SELECT '00000000-0000-0000-0000-000000000000'::UUID AS uid
),
seed_rows(name_bn, name_en, lat, lng) AS (
    VALUES
        ('ফার্মগেট বাস স্ট্যান্ড', 'Farmgate Bus Stand', 23.7561, 90.3872),
        ('উত্তরা হাউজ বিল্ডিং', 'Uttara House Building', 23.8759, 90.3996),
        ('মহাখালী বাস টার্মিনাল', 'Mohakhali Bus Terminal', 23.7776, 90.4054),
        ('শাহবাগ মোড়', 'Shahbagh More', 23.7389, 90.3958),
        ('মিরপুর ১০ গোলচত্বর', 'Mirpur 10 Circle', 23.8069, 90.3687),
        ('যাত্রাবাড়ী মোড়', 'Jatrabari Intersection', 23.7104, 90.4349),
        ('গাবতলী বাস টার্মিনাল', 'Gabtoli Bus Terminal', 23.7837, 90.3442),
        ('সায়েদাবাদ বাস টার্মিনাল', 'Sayedabad Bus Terminal', 23.7165, 90.4258),
        ('আব্দুল্লাহপুর বাস স্টপ', 'Abdullahpur Bus Stop', 23.8805, 90.4017),
        ('গুলিস্তান জিরো পয়েন্ট', 'Gulistan Zero Point', 23.7261, 90.4106)
)
INSERT INTO public.stops (name_bn, name_en, geom, status, submitted_by, confirm_count)
SELECT
    r.name_bn,
    r.name_en,
    extensions.ST_SetSRID(extensions.ST_MakePoint(r.lng, r.lat), 4326)::extensions.geography,
    'approved',
    sa.uid,
    3
FROM seed_rows r
CROSS JOIN system_actor sa
WHERE NOT EXISTS (
    SELECT 1
    FROM public.stops existing
    WHERE lower(existing.name_en) = lower(r.name_en)
      AND existing.status <> 'hidden'
);
