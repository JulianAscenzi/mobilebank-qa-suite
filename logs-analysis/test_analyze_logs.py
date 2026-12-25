"""Unit tests for MobileBank QA structured log diagnostics analyzer."""

from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import analyze_logs


class AnalyzeLogsTests(unittest.TestCase):
    def test_percentile_handles_empty_single_and_interpolated_lists(self) -> None:
        self.assertEqual(analyze_logs.percentile([], 95), 0.0)
        self.assertEqual(analyze_logs.percentile([42.0], 50), 42.0)
        self.assertEqual(analyze_logs.percentile([10.0, 20.0, 30.0, 40.0], 50), 25.0)
        self.assertEqual(analyze_logs.percentile([10.0, 20.0, 30.0, 40.0], 95), 38.5)

    def test_parse_entries_accepts_raw_and_api_trace_prefixed_json_lines(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            log_file = Path(tmp) / "api.log"
            log_file.write_text(
                "\n"
                "not-json-at-all\n"
                "2026-12-09T12:00:00Z INFO API_TRACE "
                + json.dumps({"method": "GET", "path": "/api/v1/health", "status": 200, "durationMs": 5})
                + "\n"
                + json.dumps({"path": "/missing-status"})
                + "\n"
                + json.dumps({"method": "POST", "path": "/api/v1/transfers", "status": 422, "errorCode": "ERR_LIMIT", "durationMs": 18})
                + "\n",
                encoding="utf-8",
            )
            entries = analyze_logs.parse_entries(log_file)
            self.assertEqual(len(entries), 2)
            self.assertEqual(entries[0]["path"], "/api/v1/health")
            self.assertEqual(entries[1]["errorCode"], "ERR_LIMIT")

    def test_build_summary_and_render_markdown_compute_latencies_and_error_rates(self) -> None:
        entries = [
            {"timestamp": "t1", "correlationId": "c1", "method": "GET", "path": "/accounts", "status": 200, "errorCode": "NONE", "durationMs": 10},
            {"timestamp": "t2", "correlationId": "c2", "method": "GET", "path": "/accounts", "status": 200, "errorCode": "NONE", "durationMs": 30},
            {"timestamp": "t3", "correlationId": "c3", "method": "POST", "path": "/transfers", "status": 400, "errorCode": "ERR_SOAP_FAULT", "durationMs": 50},
            {"timestamp": "t4", "correlationId": "c4", "method": "POST", "path": "/transfers", "status": 500, "errorCode": "ERR_INTERNAL", "durationMs": 90},
        ]
        summary = analyze_logs.build_summary(entries)
        self.assertEqual(summary["totalRequests"], 4)
        self.assertEqual(summary["statusBuckets"], {"2xx": 2, "4xx": 1, "5xx": 1})
        self.assertEqual(summary["errorRatePercent"], 50.0)
        self.assertEqual(summary["errorCodes"], {"ERR_SOAP_FAULT": 1, "ERR_INTERNAL": 1})
        self.assertEqual(summary["endpoints"]["GET /accounts"]["p50Ms"], 20.0)
        self.assertEqual(summary["endpoints"]["POST /transfers"]["maxMs"], 90.0)
        self.assertEqual(len(summary["recentErrors"]), 2)

        md = analyze_logs.render_markdown(summary, Path("logs/mobilebank-api.log"))
        self.assertIn("## Endpoint Latency & Volume", md)
        self.assertIn("`ERR_SOAP_FAULT`", md)
        self.assertIn("`c3`", md)

    def test_main_writes_markdown_and_json_reports(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            log_file = root / "in.log"
            out_md = root / "out" / "report.md"
            out_json = root / "out" / "summary.json"
            log_file.write_text(
                json.dumps({"method": "GET", "path": "/ping", "status": 200, "durationMs": 12}) + "\n",
                encoding="utf-8",
            )
            old_argv = sys.argv
            try:
                sys.argv = [
                    "analyze_logs.py",
                    "--input", str(log_file),
                    "--output", str(out_md),
                    "--json-output", str(out_json),
                ]
                analyze_logs.main()
            finally:
                sys.argv = old_argv

            self.assertTrue(out_md.exists())
            self.assertTrue(out_json.exists())
            payload = json.loads(out_json.read_text(encoding="utf-8"))
            self.assertEqual(payload["totalRequests"], 1)
            self.assertEqual(payload["statusBuckets"], {"2xx": 1})


if __name__ == "__main__":
    unittest.main()
