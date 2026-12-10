#!/usr/bin/env python3
"""
MobileBank QA Log Diagnostics Analyzer
Parses structured JSON log entries from logs/mobilebank-api.log,
computes endpoint latency percentiles (avg, p50, p95, max),
groups HTTP errors & error codes, and outputs Markdown + JSON reports.
"""

import argparse
import json
import math
from collections import Counter, defaultdict
from pathlib import Path


def percentile(sorted_values: list[float], pct: float) -> float:
    if not sorted_values:
        return 0.0
    if len(sorted_values) == 1:
        return float(sorted_values[0])
    rank = (pct / 100.0) * (len(sorted_values) - 1)
    low = math.floor(rank)
    high = math.ceil(rank)
    if low == high:
        return float(sorted_values[low])
    weight = rank - low
    return sorted_values[low] * (1.0 - weight) + sorted_values[high] * weight


def parse_entries(log_path: Path) -> list[dict]:
    entries: list[dict] = []
    if not log_path.exists():
        return entries

    for line in log_path.read_text(encoding="utf-8").splitlines():
        raw = line.strip()
        if not raw:
            continue
        if "API_TRACE " in raw:
            raw = raw.split("API_TRACE ", 1)[1].strip()
        try:
            obj = json.loads(raw)
            if isinstance(obj, dict) and "path" in obj and "status" in obj:
                entries.append(obj)
        except json.JSONDecodeError:
            continue
    return entries


def build_summary(entries: list[dict]) -> dict:
    total = len(entries)
    status_buckets = Counter()
    error_codes = Counter()
    endpoint_latencies: dict[str, list[float]] = defaultdict(list)
    endpoint_counts: Counter = Counter()
    error_samples: list[dict] = []

    for item in entries:
        status = int(item.get("status", 0))
        bucket = f"{status // 100}xx"
        status_buckets[bucket] += 1

        endpoint = f"{item.get('method', 'UNKNOWN')} {item.get('path', '/')}"
        endpoint_counts[endpoint] += 1
        endpoint_latencies[endpoint].append(float(item.get("durationMs", 0)))

        err_code = item.get("errorCode", "NONE")
        if status >= 400 or (err_code and err_code != "NONE"):
            error_codes[err_code] += 1
            if len(error_samples) < 25:
                error_samples.append({
                    "timestamp": item.get("timestamp"),
                    "correlationId": item.get("correlationId"),
                    "endpoint": endpoint,
                    "status": status,
                    "errorCode": err_code,
                    "durationMs": item.get("durationMs")
                })

    all_latencies = sorted(
        lat for lats in endpoint_latencies.values() for lat in lats
    )
    endpoint_stats = {}
    for ep, lats in sorted(endpoint_latencies.items()):
        s = sorted(lats)
        endpoint_stats[ep] = {
            "count": len(s),
            "minMs": round(s[0], 2),
            "avgMs": round(sum(s) / len(s), 2),
            "p50Ms": round(percentile(s, 50), 2),
            "p95Ms": round(percentile(s, 95), 2),
            "maxMs": round(s[-1], 2),
        }

    error_total = status_buckets.get("4xx", 0) + status_buckets.get("5xx", 0)
    return {
        "totalRequests": total,
        "statusBuckets": dict(status_buckets),
        "errorRatePercent": round((error_total / total) * 100, 2) if total else 0.0,
        "overallLatencyMs": {
            "avg": round(sum(all_latencies) / len(all_latencies), 2) if all_latencies else 0.0,
            "p50": round(percentile(all_latencies, 50), 2),
            "p95": round(percentile(all_latencies, 95), 2),
            "max": round(all_latencies[-1], 2) if all_latencies else 0.0,
        },
        "errorCodes": dict(error_codes),
        "endpoints": endpoint_stats,
        "recentErrors": error_samples,
    }


def render_markdown(summary: dict, log_path: Path) -> str:
    lines = [
        "# MobileBank Server Log Diagnostics Report",
        "",
        f"- **Source Log**: `{log_path}`",
        f"- **Total Traced Requests**: {summary['totalRequests']}",
        f"- **Status Breakdown**: {summary['statusBuckets']}",
        f"- **4xx/5xx Rate**: {summary['errorRatePercent']}%",
        f"- **Overall Latency**: avg `{summary['overallLatencyMs']['avg']} ms` | "
        f"p50 `{summary['overallLatencyMs']['p50']} ms` | "
        f"p95 `{summary['overallLatencyMs']['p95']} ms` | "
        f"max `{summary['overallLatencyMs']['max']} ms`",
        "",
        "## Endpoint Latency & Volume",
        "",
        "| Endpoint | Count | Min (ms) | Avg (ms) | p50 (ms) | p95 (ms) | Max (ms) |",
        "|---|---:|---:|---:|---:|---:|---:|",
    ]
    for ep, stats in summary["endpoints"].items():
        lines.append(
            f"| `{ep}` | {stats['count']} | {stats['minMs']} | {stats['avgMs']} | "
            f"{stats['p50Ms']} | {stats['p95Ms']} | {stats['maxMs']} |"
        )

    lines.extend(["", "## Error Code Distribution", ""])
    if summary["errorCodes"]:
        lines.append("| Error Code | Occurrences |")
        lines.append("|---|---:|")
        for code, count in sorted(summary["errorCodes"].items(), key=lambda x: -x[1]):
            lines.append(f"| `{code}` | {count} |")
    else:
        lines.append("No 4xx/5xx errors recorded.")

    lines.extend(["", "## Sample Traced Errors (`X-Correlation-ID`)", ""])
    if summary["recentErrors"]:
        lines.append("| Timestamp | Correlation ID | Endpoint | Status | Error Code | Duration (ms) |")
        lines.append("|---|---|---|---:|---|---:|")
        for err in summary["recentErrors"]:
            lines.append(
                f"| `{err['timestamp']}` | `{err['correlationId']}` | `{err['endpoint']}` | "
                f"{err['status']} | `{err['errorCode']}` | {err['durationMs']} |"
            )
    else:
        lines.append("No traced error samples.")

    return "\n".join(lines) + "\n"


def main() -> None:
    parser = argparse.ArgumentParser(description="Analyze MobileBank structured API logs")
    parser.add_argument("--input", default="logs/mobilebank-api.log", help="Path to log file")
    parser.add_argument("--output", default="evidence/logs/log-analysis-report.md", help="Markdown report path")
    parser.add_argument("--json-output", default="evidence/logs/log-summary.json", help="JSON summary path")
    args = parser.parse_args()

    log_path = Path(args.input)
    entries = parse_entries(log_path)
    summary = build_summary(entries)

    out_md = Path(args.output)
    out_md.parent.mkdir(parents=True, exist_ok=True)
    out_md.write_text(render_markdown(summary, log_path), encoding="utf-8")

    out_json = Path(args.json_output)
    out_json.parent.mkdir(parents=True, exist_ok=True)
    out_json.write_text(json.dumps(summary, indent=2), encoding="utf-8")

    print(f"Analyzed {summary['totalRequests']} log entries -> {out_md} & {out_json}")


if __name__ == "__main__":
    main()
