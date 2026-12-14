"""Host tests for the Cuttlefish Recents driver. No real device is contacted."""
import unittest
from unittest.mock import Mock
import recents_guest as guest


class DriverTest(unittest.TestCase):
    def setUp(self):
        self.ui = Mock()
        self.ui.wait_for.side_effect = lambda *args, **kw: args[0] if args else kw["package"]
        self.properties = {"ro.product.name": "wutos_cf_x86_64_phone", "ro.hardware": "cutf_cvm",
                           "ro.hardware.virtual_device": "1", "ro.build.type": "userdebug",
                           "ro.build.version.sdk": "37", "sys.boot_completed": "1"}
        self.dumps = [self.task(42), self.task(42)]

    @staticmethod
    def task(task):
        return "  topResumedActivity=ActivityRecord{1243 u0 com.android.settings/.Settings t%d}" % task

    def shell(self, *args):
        if args[0] == "getprop":
            return self.properties[args[1]]
        if args[0] == "dumpsys":
            return self.dumps.pop(0)
        return {"getenforce": "Enforcing", "am get-current-user": "0",
                "pm path dev.wut.tasks": "package:/system_ext/app/WutTasks/WutTasks.apk",
                "am start -W -n dev.wut.tasks/.TasksActivity": "Status: ok",
                "am start -W -a android.settings.SETTINGS": "Status: ok",
                "input keyevent BACK": ""}[" ".join(args)]

    def test_expected_actions_only(self):
        guest.exercise(self.shell, self.ui)
        self.assertEqual([c.args[0] for c in self.ui.tap.call_args_list],
                         ["Wut Recents", "Lock · " + guest.ROW, "Unlock · " + guest.ROW,
                          "Remove task · " + guest.ROW, guest.ROW])

    def test_foreign_product(self):
        for field in self.properties:
            with self.subTest(field=field):
                old = self.properties[field]
                self.properties[field] = "other"
                with self.assertRaises(RuntimeError):
                    guest.exercise(self.shell, self.ui)
                self.ui.home.assert_not_called()
                self.properties[field] = old

    def test_changed_or_ambiguous(self):
        for invalid in ("", self.task(9), self.task(42).replace("u0", "u10"),
                        self.task(42) + "\n" + self.task(43), self.task(42).replace("}", " f}")):
            self.dumps = [self.task(42), invalid]
            with self.assertRaises(RuntimeError):
                guest.exercise(self.shell, self.ui)


if __name__ == "__main__":
    unittest.main()
