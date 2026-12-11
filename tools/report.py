#!/usr/bin/env python3
"""
Field-test CSV report generator for NearBy Alert (DestinationAlarm).

Reads exported trip CSV files produced by the debug TripRecorder and generates:
1. Per-ride PNG charts (distance + accuracy, fix-interval distribution + battery/outage timeline)
2. A Markdown summary table at <out>/SUMMARY.md

Usage:
    python tools/report.py path/to/*.csv --out docs/field-tests
"""

from __future__ import annotations

import argparse
from dataclasses import dataclass
import glob
from pathlib import Path
import sys
from typing import Iterable

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402
import pandas as pd  # noqa: E402


GAP_THRESHOLD_SEC = 45.0
ACCURACY_REJECT_THRESHOLD_M = 100.0


@dataclass
class RideMetrics:
    file_stem: str
    dest_name: str
    radius_m: int
    duration_min: float
    fix_count: int
    rejected_fix_count: int
    alarm_type: str
    alarm_distance_m: float | None
    lead_distance_m: float | None
    lead_time_sec: float | None
    lead_time_kind: str
    interval_median_s: float | None
    interval_p95_s: float | None
    interval_max_s: float | None
    acc_median_m: float | None
    acc_p95_m: float | None
    battery_drain_pct_per_hr: float | None
    gap_count: int
    watchdog_restarts: int
    gaps: list[tuple[float, float]]
    chart_distance_acc: str
    chart_intervals_battery: str


def analyze_csv(csv_path: Path) -> tuple[pd.DataFrame, RideMetrics]:
    df = pd.read_csv(csv_path)
    if df.empty:
        raise ValueError(f"CSV file is empty: {csv_path}")

    df = df.sort_values("timestamp_ms").reset_index(drop=True)
    t0_ms = float(df["timestamp_ms"].iloc[0])
    t_end_ms = float(df["timestamp_ms"].iloc[-1])
    duration_min = max((t_end_ms - t0_ms) / 60_000.0, 0.0)
    df["elapsed_min"] = (df["timestamp_ms"] - t0_ms) / 60_000.0

    dest_name = str(df["dest_name"].dropna().iloc[0]) if "dest_name" in df else csv_path.stem
    radius_m = int(df["dest_radius_m"].dropna().iloc[0]) if "dest_radius_m" in df else 0

    fixes = df[df["entry_type"] == "FIX"].copy()
    events = df[df["entry_type"] == "EVENT"].copy()

    fix_count = int(len(fixes))
    rejected_fix_count = int(
        fixes["note"].fillna("").astype(str).str.contains("POOR_ACCURACY").sum()
    )

    # Fix intervals
    intervals_s = fixes["timestamp_ms"].diff().dropna() / 1000.0
    interval_median_s = float(intervals_s.median()) if not intervals_s.empty else None
    interval_p95_s = float(intervals_s.quantile(0.95)) if not intervals_s.empty else None
    interval_max_s = float(intervals_s.max()) if not intervals_s.empty else None

    # Gap detection (> GAP_THRESHOLD_SEC between fixes, or explicit GPS_LOST -> GPS_RECOVERED)
    gaps: list[tuple[float, float]] = []
    if len(fixes) >= 2:
        fix_times = fixes["timestamp_ms"].tolist()
        for prev_ms, curr_ms in zip(fix_times[:-1], fix_times[1:]):
            dt_s = (curr_ms - prev_ms) / 1000.0
            if dt_s > GAP_THRESHOLD_SEC:
                gaps.append(((prev_ms - t0_ms) / 60_000.0, (curr_ms - t0_ms) / 60_000.0))

    # Accuracy stats
    acc_series = pd.to_numeric(fixes["accuracy_m"], errors="coerce").dropna()
    acc_median_m = float(acc_series.median()) if not acc_series.empty else None
    acc_p95_m = float(acc_series.quantile(0.95)) if not acc_series.empty else None

    # Alarm lead distance & lead time
    alarm_rows = events[events["event_type"].isin(["ALARM_FIRED", "GEOFENCE_FIRED"])]
    alarm_type = "NONE"
    alarm_distance_m = None
    lead_distance_m = None
    lead_time_sec = None
    lead_time_kind = "N/A"

    if not alarm_rows.empty:
        first_alarm = alarm_rows.iloc[0]
        alarm_type = str(first_alarm["event_type"])
        alarm_t_ms = float(first_alarm["timestamp_ms"])
        dist_val = pd.to_numeric(first_alarm["distance_m"], errors="coerce")
        if pd.notna(dist_val):
            alarm_distance_m = float(dist_val)
            lead_distance_m = float(dist_val)  # distance remaining to destination pin at alarm

        # Lead time: time until closest recorded approach after alarm, else distance / speed
        after_alarm = fixes[fixes["timestamp_ms"] >= alarm_t_ms].copy()
        after_alarm["dist_num"] = pd.to_numeric(after_alarm["distance_m"], errors="coerce")
        valid_after = after_alarm.dropna(subset=["dist_num"])
        if not valid_after.empty:
            min_idx = valid_after["dist_num"].idxmin()
            closest_row = valid_after.loc[min_idx]
            dt_sec = (float(closest_row["timestamp_ms"]) - alarm_t_ms) / 1000.0
            if dt_sec > 1.0:
                lead_time_sec = dt_sec
                lead_time_kind = "actual"
        if lead_time_sec is None and alarm_distance_m is not None:
            spd = pd.to_numeric(first_alarm["speed_mps"], errors="coerce")
            if pd.notna(spd) and float(spd) >= 0.5:
                lead_time_sec = alarm_distance_m / float(spd)
                lead_time_kind = "est"

    # Battery drain per hour (require >= 5 minutes and valid battery_pct >= 0)
    bat_df = df[pd.to_numeric(df["battery_pct"], errors="coerce") >= 0].copy()
    battery_drain_pct_per_hr = None
    if len(bat_df) >= 2 and duration_min >= 5.0:
        bat_start = float(bat_df["battery_pct"].iloc[0])
        bat_end = float(bat_df["battery_pct"].iloc[-1])
        if bat_start >= bat_end:
            battery_drain_pct_per_hr = (bat_start - bat_end) / (duration_min / 60.0)

    watchdog_restarts = int((events["event_type"] == "SERVICE_RESTARTED_BY_WATCHDOG").sum())

    stem = csv_path.stem
    metrics = RideMetrics(
        file_stem=stem,
        dest_name=dest_name,
        radius_m=radius_m,
        duration_min=duration_min,
        fix_count=fix_count,
        rejected_fix_count=rejected_fix_count,
        alarm_type=alarm_type,
        alarm_distance_m=alarm_distance_m,
        lead_distance_m=lead_distance_m,
        lead_time_sec=lead_time_sec,
        lead_time_kind=lead_time_kind,
        interval_median_s=interval_median_s,
        interval_p95_s=interval_p95_s,
        interval_max_s=interval_max_s,
        acc_median_m=acc_median_m,
        acc_p95_m=acc_p95_m,
        battery_drain_pct_per_hr=battery_drain_pct_per_hr,
        gap_count=len(gaps),
        watchdog_restarts=watchdog_restarts,
        gaps=gaps,
        chart_distance_acc=f"{stem}_distance_accuracy.png",
        chart_intervals_battery=f"{stem}_intervals_battery.png",
    )
    return df, metrics


def render_charts(df: pd.DataFrame, metrics: RideMetrics, out_dir: Path) -> None:
    fixes = df[df["entry_type"] == "FIX"].copy()
    events = df[df["entry_type"] == "EVENT"].copy()

    # Chart 1: Distance to stop + GPS accuracy over elapsed time
    fig, (ax1, ax2) = plt.subplots(2, 1, figsize=(10, 7), sharex=True)
    if not fixes.empty:
        dist_series = pd.to_numeric(fixes["distance_m"], errors="coerce")
        ax1.plot(fixes["elapsed_min"], dist_series, color="#0D47A1", linewidth=1.8, label="Distance to stop (m)")
    if metrics.radius_m > 0:
        ax1.axhline(metrics.radius_m, color="#2E7D32", linestyle="--", label=f"Target radius ({metrics.radius_m} m)")

    for _, ev in events.iterrows():
        ev_name = str(ev["event_type"])
        ev_min = float(ev["elapsed_min"])
        if ev_name == "ALARM_FIRED":
            ax1.axvline(ev_min, color="#D32F2F", linestyle="-", linewidth=1.8, label="ALARM_FIRED")
        elif ev_name == "EARLY_WARNING_FIRED":
            ax1.axvline(ev_min, color="#FFB300", linestyle="-.", linewidth=1.5, label="EARLY_WARNING")
        elif ev_name == "GEOFENCE_FIRED":
            ax1.axvline(ev_min, color="#6A1B9A", linestyle=":", linewidth=1.8, label="GEOFENCE_FIRED")

    ax1.set_ylabel("Distance (m)")
    ax1.set_title(f"{metrics.dest_name} — Distance & GPS Accuracy")
    ax1.grid(True, alpha=0.3)
    handles, labels = ax1.get_legend_handles_labels()
    by_label = dict(zip(labels, handles))
    if by_label:
        ax1.legend(by_label.values(), by_label.keys(), loc="upper right", fontsize=8)

    if not fixes.empty:
        acc_series = pd.to_numeric(fixes["accuracy_m"], errors="coerce")
        ax2.plot(fixes["elapsed_min"], acc_series, color="#00796B", linewidth=1.4, label="GPS Accuracy (m)")
    ax2.axhline(ACCURACY_REJECT_THRESHOLD_M, color="#D32F2F", linestyle="--", label="Reject threshold (100 m)")
    ax2.set_xlabel("Elapsed Time (min)")
    ax2.set_ylabel("Accuracy (m)")
    ax2.grid(True, alpha=0.3)
    ax2.legend(loc="upper right", fontsize=8)

    fig.tight_layout()
    fig.savefig(out_dir / metrics.chart_distance_acc, dpi=140)
    plt.close(fig)

    # Chart 2: Fix-interval distribution + Battery & gap/outage timeline
    fig, (ax_hist, ax_bat) = plt.subplots(2, 1, figsize=(10, 7))
    intervals_s = fixes["timestamp_ms"].diff().dropna() / 1000.0
    if not intervals_s.empty:
        clipped = intervals_s.clip(upper=60.0)
        ax_hist.hist(clipped, bins=24, color="#1565C0", edgecolor="white", alpha=0.88)
    ax_hist.set_xlabel("Fix Interval (s, clipped at 60 s)")
    ax_hist.set_ylabel("Count")
    ax_hist.set_title(f"{metrics.dest_name} — Fix Intervals, Battery & Outage Gaps")
    ax_hist.grid(True, alpha=0.3)

    bat_df = df[pd.to_numeric(df["battery_pct"], errors="coerce") >= 0]
    if not bat_df.empty:
        ax_bat.plot(
            bat_df["elapsed_min"],
            pd.to_numeric(bat_df["battery_pct"], errors="coerce"),
            color="#2E7D32",
            linewidth=2.0,
            label="Battery (%)",
        )
    for idx, (g_start, g_end) in enumerate(metrics.gaps):
        ax_bat.axvspan(
            g_start,
            g_end,
            color="#D32F2F",
            alpha=0.22,
            label=f"Gap > {int(GAP_THRESHOLD_SEC)}s" if idx == 0 else None,
        )
    wd_events = events[events["event_type"] == "SERVICE_RESTARTED_BY_WATCHDOG"]
    for idx, (_, ev) in enumerate(wd_events.iterrows()):
        ax_bat.axvline(
            float(ev["elapsed_min"]),
            color="#E65100",
            linestyle="--",
            label="Watchdog restart" if idx == 0 else None,
        )
    ax_bat.set_xlabel("Elapsed Time (min)")
    ax_bat.set_ylabel("Battery (%)")
    ax_bat.set_ylim(0, 105)
    ax_bat.grid(True, alpha=0.3)
    handles, labels = ax_bat.get_legend_handles_labels()
    if handles:
        ax_bat.legend(loc="lower left", fontsize=8)

    fig.tight_layout()
    fig.savefig(out_dir / metrics.chart_intervals_battery, dpi=140)
    plt.close(fig)


def write_markdown_summary(metrics_list: list[RideMetrics], out_dir: Path) -> Path:
    summary_path = out_dir / "SUMMARY.md"
    lines = [
        "# Field-Test Summary Report",
        "",
        "| Ride | Destination | Duration | Fixes (Rejected) | Alarm | Lead Distance | Lead Time | Fix Interval (Med / P95) | Accuracy (Med / P95) | Battery Drain | Gaps (>45s) | Watchdog Restarts |",
        "| :--- | :--- | ---: | ---: | :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |",
    ]
    for m in metrics_list:
        lead_dist = f"{m.lead_distance_m:.0f} m" if m.lead_distance_m is not None else "N/A"
        lead_time = (
            f"{m.lead_time_sec:.0f} s ({m.lead_time_kind})" if m.lead_time_sec is not None else "N/A"
        )
        int_str = (
            f"{m.interval_median_s:.1f}s / {m.interval_p95_s:.1f}s"
            if m.interval_median_s is not None and m.interval_p95_s is not None
            else "N/A"
        )
        acc_str = (
            f"{m.acc_median_m:.1f}m / {m.acc_p95_m:.1f}m"
            if m.acc_median_m is not None and m.acc_p95_m is not None
            else "N/A"
        )
        bat_str = (
            f"{m.battery_drain_pct_per_hr:.1f}%/hr"
            if m.battery_drain_pct_per_hr is not None
            else "N/A"
        )
        lines.append(
            f"| `{m.file_stem}` | {m.dest_name} ({m.radius_m}m) | {m.duration_min:.1f} min | "
            f"{m.fix_count} ({m.rejected_fix_count}) | {m.alarm_type} | {lead_dist} | {lead_time} | "
            f"{int_str} | {acc_str} | {bat_str} | {m.gap_count} | {m.watchdog_restarts} |"
        )

    lines.append("")
    lines.append("## Charts")
    lines.append("")
    for m in metrics_list:
        lines.append(f"### {m.dest_name} (`{m.file_stem}`)")
        lines.append(f"![Distance and Accuracy]({m.chart_distance_acc})")
        lines.append(f"![Fix Intervals and Battery]({m.chart_intervals_battery})")
        lines.append("")

    summary_path.write_text("\n".join(lines), encoding="utf-8")
    return summary_path


def expand_inputs(patterns: Iterable[str]) -> list[Path]:
    paths: list[Path] = []
    for raw in patterns:
        matched = glob.glob(raw)
        if matched:
            paths.extend(Path(p) for p in sorted(matched))
        else:
            p = Path(raw)
            if p.exists():
                paths.append(p)
    return [p for p in paths if p.is_file() and p.suffix.lower() == ".csv"]


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate field-test Markdown & PNG report from trip CSVs.")
    parser.add_argument("csv_files", nargs="+", help="One or more exported trip CSV paths or globs.")
    parser.add_argument("--out", default="docs/field-tests", help="Output directory for SUMMARY.md and PNGs.")
    args = parser.parse_args(argv)

    csv_paths = expand_inputs(args.csv_files)
    if not csv_paths:
        print("No matching CSV files found.", file=sys.stderr)
        return 1

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)

    all_metrics: list[RideMetrics] = []
    for csv_path in csv_paths:
        df, metrics = analyze_csv(csv_path)
        render_charts(df, metrics, out_dir)
        all_metrics.append(metrics)

    summary_path = write_markdown_summary(all_metrics, out_dir)
    print(f"Generated report for {len(all_metrics)} ride(s): {summary_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
