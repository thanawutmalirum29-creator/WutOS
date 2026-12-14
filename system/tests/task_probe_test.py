"""Task probe driver tests with no connected devices."""
import unittest
from unittest.mock import Mock, patch

import task_probe as probe


class ProbeTests(unittest.TestCase):
    active = '  topResumedActivity=ActivityRecord{234 u0 dev.wut.taskprobe/.Probe t47}'
    other = ('ACTIVITY MANAGER RECENT TASKS (dumpsys activity recents)\n'
             '  * Recent #1: Task{a0 #20 type=standard A=10100:com.android.settings}\n')
    present = other + '  * Recent #0: Task{b1 #47 type=standard A=10201:dev.wut.taskprobe}\n'

    def setUp(self):
        self.ui = Mock()
        self.ui.wait_for.side_effect = lambda name, **kw: name
        self.recent = [self.present] * 3 + [self.other]

    def shell(self, *args):
        if args == ('dumpsys', 'activity', 'activities'):
            return self.active
        if args == ('dumpsys', 'activity', 'recents'):
            return self.recent.pop(0)
        self.assertEqual(args, ('input', 'text', probe.LABEL))

    def test_removal_requires_exact_fixture(self):
        probe.exercise(self.shell, self.ui, True)
        self.ui.wait_for.assert_any_call('android:id/button1', required=probe.PROMPT, package=probe.TASKS)
        self.assertEqual([c.args[0] for c in self.ui.tap.call_args_list][-2:],
                         ['Remove task · ' + probe.ROW, 'android:id/button1'])
        self.assertEqual(self.recent, [])

    def test_local_removal_preserves_android_task(self):
        probe.exercise(self.shell, self.ui, False)
        self.ui.tap.assert_called_with('Remove WutProbe from Recents')
        self.recent = [self.present, self.present, self.other]
        self.assertRaises(RuntimeError, probe.exercise, self.shell, self.ui, False)

    def test_changed_or_duplicate_during_confirmation(self):
        for bad in (self.other, self.present.replace('#47', '#48'), self.present + self.present,
                    self.present.replace('taskprobe', 'taskprobe.extra'), '', 'error'):
            self.recent = [self.present, self.present, bad]
            self.assertRaises(RuntimeError, probe.exercise, self.shell, self.ui, True)
            self.assertNotIn('android:id/button1', [c.args[0] for c in self.ui.tap.call_args_list])

    def test_fail_closed_on_empty_or_malformed_records(self):
        for bad in ('', self.present.replace('Task{', 'Bad{'), self.other.splitlines()[0]):
            self.assertRaises(RuntimeError, probe.probe_ids, bad)
        for bad in ('', self.active.replace('u0', 'u1'), self.active + '\n' + self.active):
            self.assertRaises(RuntimeError, probe.resumed, bad)

    def test_guards_run_before_install(self):
        for mode in ('--apk', '--system'):
            with patch.dict('os.environ', {'ANDROID_SERIAL': 'synthetic'}), \
                    patch.object(probe.smoke, 'adb', return_value=b'other') as adb:
                self.assertRaises(RuntimeError, probe.run, mode, 'probe.apk')
                self.assertTrue(all(c.args[:2] == ('shell', 'getprop') for c in adb.call_args_list))
        with patch.object(probe, 'require_guest'), self.assertRaises(RuntimeError):
            probe.guard(lambda *args: 'package:dev.wut.os\npackage:dev.wut.taskprobe', True)

    def test_cleanup_only_our_successful_install(self):
        with patch.dict('os.environ', {'ANDROID_SERIAL': 'synthetic'}), patch.object(probe, 'guard'), \
                patch.object(probe, 'exercise', side_effect=RuntimeError), \
                patch.object(probe.smoke, 'adb', side_effect=[b'Failure', b'Success', b'Success']) as adb:
            self.assertRaises(RuntimeError, probe.run, '--apk', 'probe.apk')
            self.assertEqual(adb.call_count, 1)
            self.assertRaises(RuntimeError, probe.run, '--system', 'probe.apk')
            adb.assert_called_with('uninstall', probe.PROBE, timeout=180)


if __name__ == '__main__':
    unittest.main()
