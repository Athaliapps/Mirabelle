import unittest

from score import device_metrics


class DeviceMetricsTest(unittest.TestCase):
    def setUp(self):
        self.row = dict(
            retrieval_success=False,
            fallback="file",
            latency_ms=30000,
            peak_memory_mb=270,
            battery_drop_percent=1.5,
        )

    def test_fallback_is_distinct_from_automatic_retrieval(self):
        result = device_metrics([self.row, dict(self.row, fallback="text")])
        self.assertEqual({"file": 1, "text": 1}, result["fallback"])
        self.assertEqual(270, result["peak_memory_mb"])
        self.assertEqual(1.5, result["mean_battery_drop_percent"])
        self.assertEqual(30000, result["median_latency_ms"])

    def test_failure_is_not_an_automatic_success(self):
        with self.assertRaises(ValueError):
            device_metrics([dict(self.row, retrieval_success=True)])

    def test_measurements_must_be_real(self):
        for invalid in [None, float("nan"), -1, True]:
            with self.assertRaises(ValueError):
                device_metrics([dict(self.row, latency_ms=invalid)])
