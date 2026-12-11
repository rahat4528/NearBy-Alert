import tempfile
import unittest
from pathlib import Path

from tools.report import analyze_csv, main


SYNTHETIC_CSV = """timestamp_ms,iso_utc,entry_type,event_type,latitude,longitude,accuracy_m,speed_mps,distance_m,battery_pct,service_state,trigger_state,dest_name,dest_lat,dest_lng,dest_radius_m,note
1700000000000,2023-11-14T22:13:20Z,FIX,NONE,23.8000,90.4000,15.0,10.0,4500.0,80,TRACKING,consec=0;preWarn=false;fired=false,Farmgate,23.7561,90.3872,300,
1700000300000,2023-11-14T22:18:20Z,FIX,NONE,23.7800,90.3950,20.0,12.0,2200.0,79,TRACKING,consec=0;preWarn=false;fired=false,Farmgate,23.7561,90.3872,300,
1700000500000,2023-11-14T22:21:40Z,FIX,NONE,23.7600,90.3880,180.0,0.0,440.0,79,TRACKING,consec=0;preWarn=false;fired=false;ignored=POOR_ACCURACY,Farmgate,23.7561,90.3872,300,POOR_ACCURACY
1700000550000,2023-11-14T22:22:30Z,EVENT,EARLY_WARNING_FIRED,23.7620,90.3880,12.0,15.0,660.0,78,APPROACHING,consec=0;preWarn=true;fired=false,Farmgate,23.7561,90.3872,300,FAST_BUS_SPEED_LOOKAHEAD
1700000590000,2023-11-14T22:23:10Z,FIX,NONE,23.7580,90.3872,10.0,10.0,210.0,78,TRACKING,consec=1;preWarn=true;fired=false,Farmgate,23.7561,90.3872,300,
1700000600000,2023-11-14T22:23:20Z,FIX,NONE,23.7570,90.3872,9.0,10.0,100.0,78,ALARM_TRIGGERED,consec=2;preWarn=true;fired=true,Farmgate,23.7561,90.3872,300,
1700000600000,2023-11-14T22:23:20Z,EVENT,ALARM_FIRED,23.7570,90.3872,9.0,10.0,100.0,78,ALARM_TRIGGERED,consec=2;preWarn=true;fired=true,Farmgate,23.7561,90.3872,300,
"""


class ReportToolTest(unittest.TestCase):
    def test_analyze_csv_and_generate_charts(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp_dir = Path(tmp)
            csv_file = tmp_dir / "trip_1_farmgate.csv"
            csv_file.write_text(SYNTHETIC_CSV, encoding="utf-8")

            out_dir = tmp_dir / "out"
            rc = main([str(csv_file), "--out", str(out_dir)])
            self.assertEqual(rc, 0)

            summary = out_dir / "SUMMARY.md"
            self.assertTrue(summary.exists())
            text = summary.read_text(encoding="utf-8")
            self.assertIn("Farmgate (300m)", text)
            self.assertIn("ALARM_FIRED", text)
            self.assertIn("100 m", text)
            self.assertTrue((out_dir / "trip_1_farmgate_distance_accuracy.png").exists())
            self.assertTrue((out_dir / "trip_1_farmgate_intervals_battery.png").exists())

            _, metrics = analyze_csv(csv_file)
            self.assertEqual(metrics.fix_count, 5)
            self.assertEqual(metrics.rejected_fix_count, 1)
            self.assertAlmostEqual(metrics.duration_min, 10.0, places=2)
            self.assertGreater(metrics.gap_count, 0)
            self.assertIsNotNone(metrics.battery_drain_pct_per_hr)


if __name__ == "__main__":
    unittest.main()
