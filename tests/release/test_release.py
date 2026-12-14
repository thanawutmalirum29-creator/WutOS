import unittest
from scripts.release import baseline, version, REPO


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        self.asset = dict(name="WutOS.apk", state="uploaded", size=150000,
                          digest="sha256:" + "1" * 64,
                          browser_download_url=f"https://github.com/{REPO}/releases/download/v0.2.0/WutOS.apk")
        self.last = dict(tag_name="v0.2.0", published_at="2026-12-14", prerelease=False,
                         draft=False, assets=[self.asset])

    def test_first_stable(self):
        self.assertIsNone(baseline([dict(self.last, prerelease=True, tag_name="v0.1.1-dev.1")], "0.2.0"))
        self.assertEqual(baseline([self.last], "0.10.0"), ("v0.2.0", self.asset))

    def test_reject_bad_versions_and_reuse(self):
        for bad in ("0.02.1", "v1", "1.0.0-beta", "1.0", "0.1.999999999", "0.1.2\n"):
            self.assertRaises(ValueError, version, bad)
        for bad in ("0.1.1", "0.1.2", "0.2.0"):
            self.assertRaises(ValueError, baseline, [self.last], bad)
        self.assertRaises(ValueError, baseline, [dict(self.last, draft=True)], "0.2.0")

    def test_reject_bad_baseline(self):
        for assets in ([], [self.asset]*2, [dict(self.asset, digest=None)],
                       [dict(self.asset, browser_download_url="https://example.org/WutOS.apk")],
                       [dict(self.asset, size=0)], [dict(self.asset, state="pending")]):
            self.assertRaises(ValueError, baseline, [dict(self.last, assets=assets)], "0.2.1")
