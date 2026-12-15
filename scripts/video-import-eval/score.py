#!/usr/bin/env python3
"""Offline, fail-closed release gate for human-annotated video-import evaluations."""
import argparse
import json
import math
import statistics
import sys
from collections import Counter
from pathlib import Path


def device_metrics(rows):
    fallback = Counter()
    for row in rows:
        mode = row.get("fallback")
        if mode not in ("none", "file", "text"):
            raise ValueError("Record fallback as none, file, or text")
        if mode != "none":
            if row["retrieval_success"]:
                raise ValueError("Do not credit fallback as automatic retrieval")
            fallback[mode] += 1
        for key in ("latency_ms", "peak_memory_mb", "battery_drop_percent"):
            value = row.get(key)
            if type(value) not in (int, float) or not math.isfinite(value) or value < 0:
                raise ValueError(f"Missing or invalid {key}")
        if row["battery_drop_percent"] > 100 or row["peak_memory_mb"] == 0:
            raise ValueError("Invalid physical device readings")
    return {
        "fallback": dict(fallback),
        "median_latency_ms": statistics.median(row["latency_ms"] for row in rows),
        "peak_memory_mb": max(row["peak_memory_mb"] for row in rows),
        "mean_battery_drop_percent": statistics.mean(row["battery_drop_percent"] for row in rows),
    }


def score(path, device=False):
    rows = [json.loads(line) for line in path.read_text().splitlines() if line.strip()]
    if len(rows) != 60 or len({r['id'] for r in rows}) != 60 or len({r['url'] for r in rows}) != 60:
        raise ValueError('Require exactly 60 distinct videos and case IDs')
    if Counter(r['platform'] for r in rows) != Counter(youtube=20, tiktok=20, instagram=20):
        raise ValueError('Require 20 videos per platform')
    required = {'short', 'long', 'no_captions', 'sparse_description', 'conflicting_numbers', 'silent', 'multiple_recipes'}
    if not required <= {r['scenario'] for r in rows}:
        raise ValueError('Required scenarios are missing')
    for platform in ('youtube', 'tiktok', 'instagram'):
        if {r['language'] for r in rows if r['platform'] == platform} != {'en', 'fr'}:
            raise ValueError('Each platform must include English and French')
    for row in rows:
        if row.get('annotated') is not True or type(row['retrieval_success']) is not bool:
            raise ValueError('Unannotated case or invalid retrieval outcome')
        annotation = json.loads((path.parent / row['annotation_file']).read_text())
        json.loads((path.parent / row['output_file']).read_text())
        if not annotation.get('reviewer') or not isinstance(annotation.get('facts'), list) or not isinstance(annotation.get('missing_fields'), list) or not isinstance(annotation.get('evidence'), list):
            raise ValueError('Incomplete annotation')
        for key in ('numeric_predicted', 'numeric_correct', 'invented_numeric'):
            if type(row[key]) is not int or row[key] < 0:
                raise ValueError('Numeric counts must be non-negative integers')
        if row['numeric_correct'] > row['numeric_predicted']:
            raise ValueError('Correct facts exceed predictions')
        if not row['retrieval_success'] and row['numeric_predicted']:
            raise ValueError('Do not count fallback output as video retrieval')
    retrieval = {p: sum(r['retrieval_success'] for r in rows if r['platform'] == p) / 20 for p in ('youtube', 'tiktok', 'instagram')}
    predicted = sum(r['numeric_predicted'] for r in rows)
    precision = sum(r['numeric_correct'] for r in rows) / predicted if predicted else 0
    missing = [r for r in rows if r['missing_information_case']]
    invented = sum(r['invented_numeric'] for r in missing)
    passed = all(v >= .9 for v in retrieval.values()) and precision >= .95 and bool(missing) and invented == 0
    result = {'retrieval_by_platform': retrieval, 'numeric_precision': precision, 'missing_case_invented_numbers': invented, 'release_gate_passed': passed}
    if device:
        result.update(device_metrics(rows))
    return result


if __name__ == '__main__':
    try:
        parser = argparse.ArgumentParser()
        parser.add_argument('results', type=Path)
        parser.add_argument('--device', action='store_true', help='Require on-device measurements')
        args = parser.parse_args()
        result = score(args.results, args.device)
        print(json.dumps(result, indent=2))
        sys.exit(0 if result['release_gate_passed'] else 1)
    except (KeyError, ValueError, OSError, IndexError) as error:
        print(f'Incomplete evaluation: {error}', file=sys.stderr)
        sys.exit(2)
