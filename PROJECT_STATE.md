# สถานะโครงการ · 14 ธันวาคม 2026

## การตรวจการติดตั้งและ Recents บน Android 17

* [PR 14](https://github.com/thanawutmalirum29-creator/WutOS/pull/14) รวมที่ `0360021` เนื้อหาตรงกับ [CI 1b2a28e](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49286586901) ผ่านการทดสอบ API 35 และการอัปเดตด้วยกุญแจทดสอบ ในเครื่องรัน `WUT_UNSIGNED_ONLY=true bash scripts/verify.sh` ผ่าน รวม 19 กรณีสำหรับการเผยแพร่และกุญแจ lint ไม่มีข้อผิดพลาดและมีคำเตือนเดิม 4 รายการ
* `5a26fd8` เพิ่มการเทียบตัวตนการติดตั้ง Home และ Browser ระหว่างตรวจสล็อต ตรวจตัวอ่านข้อมูลกับ Android 17 และแพ็กเกจ Settings บน AVD ได้ แต่ SystemUI ของ AVD ที่ไม่มี KVM ไม่ตอบสนองระหว่างบูต ก่อนติดตั้ง WutOS จึงย้ายการตรวจ APK ไปยังเครื่องที่มี KVM แยกจาก Cuttlefish
* `bash system/check.sh` และ `bash system/tests/compile_recents.sh` ผ่านในเครื่อง รวมการตรวจ WutProbe ด้วยข้อมูลจำลอง 6 กรณีและสร้าง APK ทดสอบ ไม่มีการบูตอิมเมจ WutOS, ใช้สิทธิ์ WutTasks หรือเปลี่ยนสล็อตจริงบน Cuttlefish

## เตรียมลงนามและส่งรุ่น

* `ee20ced` เพิ่มคำสั่ง [setup บนเครื่องเจ้าของ](docs/signing.md) ตรวจสำเนาก่อนตั้งค่าบน GitHub ผลทดสอบกุญแจ 13 กรณีผ่านโดยใช้ไฟล์ชั่วคราวและ GitHub จำลอง ยังไม่ได้ตั้งค่า Secrets จริง
* แยก [การสร้างไฟล์ทดสอบกับการเผยแพร่](BUILD.md) ทดลองคำสั่งลงนามใน APK Edition ด้วยกุญแจชั่วคราวกับบิลด์ 3 จาก `WUT_UNSIGNED_ONLY=true bash scripts/verify.sh` ผ่านการตรวจ v2/v3, zipalign, เวอร์ชัน ใบรับรอง และ SHA-256 ปฏิเสธรุ่นและลายนิ้วมือที่ผิด ตรวจการเลือกไฟล์จาก run จำลอง 3 กรณีด้วย `python3 -m unittest discover -s tests/release -p test_candidate.py` ผ่าน ยังไม่ได้รันงานลงนามหรือเผยแพร่บน GitHub

## หลักฐานผลรวม · 14 ธันวาคม 2026

รวม [PR 11](https://github.com/thanawutmalirum29-creator/WutOS/pull/11) ที่ [b7a3e0e](https://github.com/thanawutmalirum29-creator/WutOS/commit/b7a3e0e2bf2f8c8f3ba06d16b9408e21de449234) ก่อน [PR 12](https://github.com/thanawutmalirum29-creator/WutOS/pull/12) ที่ [987dfd6](https://github.com/thanawutmalirum29-creator/WutOS/commit/987dfd64041143289c46f552e299b4e6b62c6508) ตรวจแล้วว่า Git tree หลังรวมแต่ละ PR ตรงกับรุ่นที่ทดสอบ ไม่มีการสร้างแท็ก Stable

| ซอร์ส | ผลที่ตรวจแล้ว |
| --- | --- |
| b7a3e0e | [APK หลังรวม PR 11](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49275062190) ผ่านการติดตั้งทับ การแจ้งเตือน การยืนยันอัปเดตตัวเอง Recents, Control Center, IME และสำรองการตั้งค่า |
| a365d14 | [System Edition](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49275244197/job/151603580224) คอมไพล์ WutTasks กับ API ของ Android 17 ผ่านทั้ง AAPT2 และ D8 ตรวจแพตช์ Android 17 r2, overlay, การกรอง Task 128 แบบ และสถานะจำลองของ SystemUI, OTA กับการบูตผ่าน |
| a365d14 | [APK Edition](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49275244096) ผ่านบน API 35 ตรวจการปฏิเสธกุญแจต่างกัน การเก็บข้อมูลทั้ง 3 บิลด์ การแจ้งเตือน การติดตั้งผ่าน Android, Recents, แผงควบคุม, IME และการสำรองข้อมูล ระบบข้ามขั้นตอนลงนามถาวรและเผยแพร่ตามเงื่อนไขของ PR |
| API 26 x86 | ตรวจด้วยแอปจาก 1cc5933 ซึ่งซอร์ส APK ตรงกับ 4522e4e และ a365d14 งานรายวันมี PERIODIC 1 วัน และ PERSISTED หยุดแอปและเปิด Home ใหม่แล้วตรวจพบงาน เมื่อปิดตรวจอัตโนมัติ Android ยกเลิกงานและแอปปิดแจ้งเตือนด้วย จากนั้นทดสอบติดตั้งทับเป็น 0.2.1 จำลองด้วยกุญแจทดสอบเดิมขณะเปิดแจ้งเตือน จากนั้นรีบูตและเทียบ boot ID พบงานก่อนเปิด Home ตรวจ SHA-256 ของ APK, UID, firstInstallTime และตัวเลือกเดิมผ่าน ปิดงานอีกครั้งแล้ว Android ยืนยันว่าไม่มีงานนั้น |

ดู [วิธีตรวจบนเครื่องจำลอง](docs/qa.md) และ [คู่มือ Cuttlefish](docs/system.md) ยังไม่มีผลโทรศัพท์จริง แท็บเล็ตจริง TalkBack หรือการติดตั้งด้วยใบรับรองถาวร ยังไม่ได้สร้างและบูตอิมเมจ AOSP จึงยังทดสอบการสลับและลบ Task หรือ OTA บน Cuttlefish ไม่ได้

## WutOS 0.2.0 บิลด์ 3 · รอการตรวจรุ่น Stable

รวม [PR 11](https://github.com/thanawutmalirum29-creator/WutOS/pull/11) ที่ [b7a3e0e](https://github.com/thanawutmalirum29-creator/WutOS/commit/b7a3e0e2bf2f8c8f3ba06d16b9408e21de449234) จาก 4522e4e แล้ว [APK Edition บน API 35](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49273302728/job/151597416830) ผ่านการแจ้งเตือนแบบสมัครใจ การปฏิเสธสิทธิ์ การยกเลิกงานรายวันและการไม่แจ้งซ้ำ Android ปฏิเสธ APK ที่ใช้คนละกุญแจและเก็บข้อมูลเดิม จากนั้นติดตั้งทับ 0.1.1 → 0.2.0 ด้วยกุญแจทดสอบเดียวกัน และอัปเดตตัวเองผ่านหน้าต่างยืนยันของ Android เป็น 0.2.1 จำลอง ตรวจ SHA-256, session หลังโปรเซสเริ่มใหม่ เลขบิลด์ ลายเซ็นและข้อมูลตัวอย่างผ่านทั้งสองช่วง รวม UID และ firstInstallTime ดู [วิธีทดสอบ](tests/upgrade/README.md) ไม่มีการเผยแพร่ 0.2.1

[Browser CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49273302759) ทดสอบกับแพ็กเกจทางการแยกจาก WutOS อัปเกรด 0.1.9 → 0.2.0 ผ่านพร้อมภาษาอังกฤษ รหัสแอป และเวลาติดตั้งเดิม งานติดตั้งใหม่ครั้งแรกติดโควตา GitHub ดูภาพ missing-target ใน attempt 1 รันซ้ำเฉพาะ [งานติดตั้งใหม่](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49273302759/job/151600215093) ผ่านการยกเลิกก่อนให้สิทธิ์และยกเลิกใน Android จึงติดตั้งจนสำเร็จ ไฟล์ตรงกับ SHA-256 ของรุ่นทางการ

Android 8 x86 จำลองแบบซอฟต์แวร์ที่ 1cc5933 ผ่านการติดตั้งทับ 0.1.1 → 0.2.0 และการใช้ Control Center, Recents, Back, Home และหน้าจอตัวอย่างรวมจุดตัด 15% รันส่วนที่เหลือต่อจาก Recents หลังนำการถ่ายภาพหน้าต่าง FLAG_SECURE ออกจากชุดทดสอบ โค้ดแอปตรงกับ 4522e4e การตรวจสำรองการตั้งค่าด้วย `bash tests/tools/device/run.sh` ผ่านและปฏิเสธแพ็กเกจอื่นได้ จอจำลอง 1080 × 800 ที่ 160 dpi และ font_scale 1.35 ผ่านการเปิดแผงและการปิดบันทึกประวัติ เมื่อกลับเข้า Recents ยังคงปิดอยู่และเปิดใหม่ได้ เปลี่ยนขนาดจอกลับแล้ว การเรียก am start -W ตอนปรับขนาดครั้งแรกหมดเวลาแม้ Home แสดงอยู่ จึงตรวจผ่าน UI Automator โดยไม่รอผลจาก -W ในรอบจอกว้าง

## การรวม System Edition

[PR 12](https://github.com/thanawutmalirum29-creator/WutOS/pull/12) ต่อจาก b548221 ซึ่งผ่าน [System](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49272559136) และ [APK](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49272559124) แล้ว เพิ่มการยืนยันชื่อแพ็กเกจก่อนลบงานเดียว และคำสั่ง verify-recents ใน [คู่มือ](docs/system.md) จากนั้นรวมฐาน PR 11 ตรวจผลรวมด้านบนก่อนสั่งรันใหม่

`bash system/check.sh` และ `bash system/tests/compile_recents.sh` ผ่านบนโฮสต์ รวมรายการงานจำลองที่เลขเปลี่ยน ซ้ำและผิดผู้ใช้ การทดสอบบน Cuttlefish ยังไม่เกิดขึ้น ต้องมี Linux x86_64 พร้อม KVM, RAM 64 GB และพื้นที่ว่าง 400 GB ตรวจ Soong, SystemUI, Quickstep, WutTasks และ OTA บนเครื่องนั้นแยกกัน

[System CI ที่ a1aade1](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49271171210) ผ่านการคอมไพล์ WutTasks กับ Android 17 และการตรวจแพตช์ เพิ่มการตรวจแผงขณะใช้นิ้วและเมื่อ Android จำกัดการเข้าถึง ทดสอบบนโฮสต์ปฏิเสธสถานะผิด 13 แบบใน smoke และอีก 11 แบบในขั้นสร้างและตรวจบูต ตรวจ OTA เดิม 6 ชุดและการเปลี่ยนสล็อตจำลอง 3 ชุด รวมตรวจเวลา ระดับแพตช์ บูตใหม่และ snapshot merge ไม่มีการส่งคำสั่งติดตั้ง OTA

ตรวจ [CI ของ 7f662b8](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49267129870) ก่อนแก้ไข จากนั้นเพิ่ม WutTasks แยก UID เฉพาะ System Edition ทดสอบการกรอง 128 แบบ งานเปลี่ยนตัว การล็อก และการตรวจสิทธิ์กับ ADB จำลองผ่าน ตรวจ API ใน Android 17 r2 และคอมไพล์ Java กับ android-all 17-robolectric-16653203 ผ่าน AAPT2 และ D8 ยังไม่มีผล Soong หรือการสลับงานในเครื่องที่บูตจริง

## SystemUI และ OTA สำหรับ Cuttlefish · PR 12

จากฐาน `bd4cbce` [System CI ที่ a84f22a](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49266584950) ผ่าน รวมการตรวจไฟล์จริงจาก Android 17 เทียบ overlay และการปฏิเสธสถานะแผงจำลองที่ผิด เพิ่มสคริปต์ตรวจ OTA A/B แบบเต็มด้วยลายเซ็นทดสอบของ AOSP เฉพาะเครื่องเสมือน ตรวจไฟล์จำลองบนโฮสต์ 6 กรณีผ่าน ยังไม่ได้สร้าง OTA จริง เครื่องนี้มี RAM 16 GiB พื้นที่ว่างน้อยกว่า 30 GiB และไม่มี KVM

## ตรวจเครื่องจำลอง API 26 และ API 35

ที่ 1cc5933 ใช้ Android 8 API 26 x86 แบบ software emulation กับ `bash tests/upgrade/run.sh --device` ผ่านการเก็บข้อมูลจาก 0.1.1 (2) เป็น 0.2.0 (3) ด้วยใบรับรองทดสอบเดียวกัน แผงควบคุมและการล็อกรายการผ่าน แต่ Android 8 ป้องกันภาพหน้าจอ Recents ด้วย FLAG_SECURE จึงตัดการบันทึกภาพหน้านี้ออกโดยคงการทดสอบการใช้งานไว้ [Android 15](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49271997226/job/151592987728) ผ่านการปฏิเสธกุญแจต่างกัน การเก็บข้อมูล การปิดและเปิดแจ้งเตือน และติดตั้งตัวเองผ่าน Android ตรง SHA-256 แต่ขั้นยืนยันผลของชุดทดสอบอ่าน metadata ที่ไม่มีแล้ว จึงแก้ให้ตรวจจาก session ที่บันทึกกับแพ็กเกจที่ติดตั้งจริงแทน [Browser](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49271997205/job/151592347706) ภาพ missing-target พบ GitHub จำกัดโควตาการตรวจรุ่น เก็บการตรวจผ่านเครือข่ายจริงไว้

[APK](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49270576840) และ [Browser](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49270576821) ที่ 1a51aec ผ่าน รวมการเปิดซ้ำ ล็อก ล้างประวัติ และกลับ Home

## ตรวจการติดตั้งทับใน Android 15 และการแจ้งเตือน

[APK CI ที่ 9f05d7b](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49269452601/job/151584231090) ผ่าน Android คืน INSTALL_FAILED_UPDATE_INCOMPATIBLE เมื่อกุญแจต่างกัน ตรวจข้อมูล 0.1.1 หลังถูกปฏิเสธแล้วจึงติดตั้งทับเป็น 0.2.0 ด้วยกุญแจทดสอบเดียวกัน ตรวจไฟล์ส่วนตัว โฟลเดอร์ไทย dock คีย์บอร์ด การตั้งค่า UID และ firstInstallTime ผ่านทั้งสองรอบ เพิ่มการทดสอบการแจ้งเตือนและ Android PackageInstaller สำหรับตัวแอปเองด้วยรุ่นถัดไปจำลอง ตรวจ build-only ของชุดทดสอบและ scripts/verify.sh แล้ว ต้องดูผล CI บน Android ของ HEAD ใหม่แยกต่างหาก

เพิ่ม [Wut Recents และแผงควบคุม](docs/control.md) ที่ Home และหน้ารอง ใช้ TMPDIR=/dev/shm bash scripts/verify.sh ผ่าน SDK 36 และ lint 0 errors 4 warnings เดิม ตรวจภาพงาน Browser ที่ 393d64b และ 9f05d7b พบว่ายังค้างที่ปุ่มดาวน์โหลดและหน้าว่างตามลำดับ เพิ่มการรอให้ Android ประมวลผลการติดตั้งและแสดง Home ครบก่อนแตะ ยังต้องตรวจผลรวมใน CI

ตรวจ [APK](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49266897653) และ [Browser](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49266897629) ที่ c6399b2 ผ่านบน API 35 รวมแผงควบคุม สำรองการตั้งค่าและคืน IME [log เดิม](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49266897653/job/151575468274) ยืนยัน Seeded ที่ 0.1.1 (2) และ Retained ที่ 0.2.0 (3) จาก smoke.py ย้ายการเรียกไปยัง workflow บิลด์ทดสอบเพียงจุดเดียว และเพิ่มการตรวจข้อมูลหลัง Android ปฏิเสธกุญแจต่างกัน ตรวจ GitHub พบ Environments 0 และอ่านชื่อ Secrets และ Variables ไม่ได้ (403) ไม่สร้างกุญแจใหม่

## ย้ายการตั้งค่าและเพิ่มแผงควบคุมใน Home · PR 11

จาก `956f920` เพิ่ม SAF ที่อ่านกลับเพื่อตรวจไฟล์ก่อนรายงานผล และให้ดูก่อนยืนยันการนำเข้า ทดสอบ round trip และกรณีผิดรูปแบบ 25 แบบบนโฮสต์ผ่าน ตรวจ SDK 36 ด้วย `bash scripts/verify.sh` ผ่าน lint 0 errors 4 warnings เดิม แผงควบคุมใช้ Android Settings และ panels ตาม API ขณะนี้มีแบบทดสอบติดตั้งทับและทดสอบการตั้ง Home เพิ่มแล้ว แยกผลการรันบน Android ไว้ต่างหาก

## รับช่วงหลัง PR 10 · ตรวจการลงนาม

ฐาน WutOS `bd4cbce` และ Wut Browser `f38df59` ไม่มี PR เปิดอยู่เมื่อรับช่วง ไฟล์สาธารณะมีเฉพาะ Alpha 1 และ Developer Preview 1 ส่วน API รุ่น Stable ของ WutOS คืน 404 ชื่อไฟล์ใน Git และตัวแปรของเครื่องไม่พบกุญแจ GitHub Environments คืน 0 รายการ ส่วน Secrets และ Variables ระดับคลังอ่านชื่อไม่ได้ (403) **ยังไม่ยืนยันว่าไม่มีสำเนาอื่น** จึงไม่สร้างกุญแจถาวรและไม่เผยแพร่ Stable

เพิ่ม `scripts/release-key.py audit` และตรวจซ้ำก่อน `create` พร้อม [ขั้นตอนสำหรับเจ้าของ](docs/signing.md) ทดสอบจำลอง 9 กรณีด้วย `python3 -m unittest discover -s tests/release -p 'test_release_key.py'` ผ่านเมื่อใช้ TMPDIR=/dev/shm นอก Git ตรวจจริงด้วย audit หยุดเมื่อ GitHub ปฏิเสธสิทธิ์ ไม่มีการส่งหรือเขียนค่าใด ตรวจ Wut Keyboard 1.0.0 ข้ามสองคลังและ `scripts/browser-release.py` ผ่านกับ Browser 0.2.0 code 11 ใบรับรองและแฮชตรงเดิม

## เริ่มพัฒนา 0.2.0 · versionCode 3

APK ที่แจกให้ดาวน์โหลดยังเป็น **0.1.1 Developer Preview 1** ดู SHA-256 ด้านล่าง รหัส 0.2.0 ใน WutOS หมายถึงซอร์สระหว่างพัฒนา ส่วน Wut Browser 0.2.0 คือรุ่นเสถียรที่ต้นทางเผยแพร่แล้ว

| หลักฐาน | สิ่งที่ตรวจ |
| --- | --- |
| [PR 8](https://github.com/thanawutmalirum29-creator/WutOS/pull/8) · `9c404d3` → `9d3034c` | เปรียบเทียบ tree แล้วตรงกัน [APK CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49245242210) ผ่านบน Android 15 รวมการเปิด Home, พักจอ, AOD, ทดสอบ IME แยก UID พร้อมคืนค่า และ Android tools fixture ในเครื่อง `bash scripts/verify.sh` ผ่าน Tools 44 ข้อ นโยบายอัปเดต 98 ข้อ เส้นทางอัปเกรด 4 แบบ และ transfer 8 กรณี |
| [Browser CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49245242257) · `9c404d3` | การตรวจแป้นร่วม การติดตั้งและอัปเกรดผ่าน คราวนี้ตรวจเพิ่มว่า Wut Settings แจ้งว่ารุ่น 0.2.0 code 11 ยังไม่รองรับลิงก์ทั่วไปและไม่เปลี่ยนค่าเดิม ทดสอบ Update all จาก 0.1.9 ซ้ำเพราะมีการเปลี่ยนแปลงโค้ดศูนย์อัปเดต ตรวจภาษาอังกฤษ รหัสแอป เวลาแรกติดตั้งและแฮชไฟล์หลังอัปเกรดผ่าน |
| Files และ Performance | ทดสอบ DocumentsProvider จำลอง 2,003 รายการใน Android ค้นหาชื่อไทยเกินรายการที่ 2,000 การยกเลิกและล้างคำค้น รวมทั้งการเริ่มวัดใหม่ใน Performance ผ่าน ทดสอบเกณฑ์เฟรมกับเวลาแต่ละเฟรมบนโฮสต์ ยังไม่ได้เทียบ GPU หรือวัดประสิทธิภาพจริงบนเครื่องอ้างอิง |
| ขีดจำกัด API | ทดสอบตรรกะ HTTP 403/429 และเวลารอด้วยข้อมูลจำลอง บน Android ตรวจการใช้เวลารอร่วมกันทั้งสองคลังโดยไม่มีการเชื่อมต่อ ยังไม่ได้ทำให้บริการจริงจำกัดคำขอหรือทดสอบสลับ Wi-Fi บนเครื่องจริง |
| [PR 6](https://github.com/thanawutmalirum29-creator/WutOS/pull/6) · `50e3552` → `919775a` | [CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49245495818) ผ่าน build และ Android งาน sign และ publish ถูกข้ามใน PR ตามที่ตั้งใจไว้ ตรวจ `actionlint` และจำลอง ADB ยอมรับการอัปเกรด ปฏิเสธแฮชผิดและ app ID เปลี่ยน ใช้กุญแจชั่วคราวตรวจบิลด์ 3 กับรายการ GitHub จริงที่มีแต่ prerelease และกับรุ่นก่อนหน้าจำลองที่ลงนามด้วยกุญแจเดียวกัน ยังไม่มีหลักฐานอัปเกรด WutOS Stable บนอุปกรณ์ |

[PR 9](https://github.com/thanawutmalirum29-creator/WutOS/pull/9) ที่ `bd9a790` รวมเข้า main `5348c94` ปรับข้อความเมื่อจำนวนไฟล์หรือผลลัพธ์ถึงขีดจำกัด [CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49246117909) ผ่าน build, Android 15, IME และ tools fixture ตรวจ lint จาก 0 errors 6 warnings ของรอบแรกกลับมาเป็น 0 errors 4 warnings เดิม ตรวจว่า tree บน main ตรงกับผลรวมของโค้ดที่ตรวจแล้ว

[CI หลังรวมระบบเผยแพร่ที่ 919775a](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49246393072) และ [CI หลังรวมทุกส่วนที่ 5348c94](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49247060735) ผ่าน รอบสุดท้ายทดสอบระบบเผยแพร่และการคืนกุญแจ 8 กรณี, Tools 44 ข้อ, นโยบายอัปเดต 98 ข้อ, lint 0 errors 4 warnings และ Android 15 รวมการคืนค่า IME เดิมครบ ขั้น sign และ publish ถูกข้ามตามเงื่อนไข push ปกติ SHA-256 ของ APK **ทดสอบ** 0.2.0 ในงานนี้คือ `4b911ab07510742b01de390f37246c0663a0cb5593a34e931e24effdb02edbdf` ห้ามใช้แทนรุ่นเผยแพร่

### System Edition

[PR 7](https://github.com/thanawutmalirum29-creator/WutOS/pull/7) · `53a86ec` → `d3bb5f7` ผ่าน [System CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49244861130) ทั้ง `bash system/check.sh` และ `bash system/tests/check_patches.sh` ทดสอบเฟรม 14 ภาพและสถานะ 10,000 รอบ ปฏิเสธความผิดปกติ 9 กรณีใน smoke เดิมและอีก 8 กรณีในขั้นสร้างและตรวจบูตจำลอง ซิงก์เฉพาะ WutOS ที่ `37fb55a` และหลังรวมโค้ดใหม่ที่ `5348c94` ด้วย `repo sync -c --fail-fast -j1 vendor/wutos` และตรวจ `repo manifest -r` ตรงกัน เครื่องมือตรวจ preprocessed APK และ uses-library ของ Soong จาก Android 17 ยอมรับ Browser ทางการ 0.2.0

**ยังไม่ได้คอมไพล์ AOSP เต็มชุดหรือบูต Cuttlefish** มีพื้นที่ว่าง 29 GiB, cgroup จำกัด RAM 16 GiB และไม่มี /dev/kvm ต้องใช้ [เครื่องเฉพาะ](docs/system.md) เก็บไฟล์ manifest ที่ resolve แล้วและบันทึก SHA-256 เมื่อสร้าง จากนั้นตรวจบูตก่อนแก้บทบาทเครื่องเสมือน

## เผยแพร่ 0.1.1 Developer Preview 1 · 08:28 UTC

- รวม [PR 4](https://github.com/thanawutmalirum29-creator/WutOS/pull/4) หลัง [APK](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49236604479) และ [Browser](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49236604492) ผ่านที่ `cf6afaa` ตรวจ tree ตรงกับ `main 37fb55a` ทั้งหมด บน API 35 การติดตั้งใหม่และอัปเกรด Browser ผ่าน Update all จาก 0.1.9 เป็น 0.2.0 ผ่าน ตรวจภาษาอังกฤษหลังเปิดใหม่ รหัสแอป เวลาติดตั้งครั้งแรกและ SHA-256 เดิมของไฟล์ต้นทาง ยังไม่ยืนยันบุ๊กมาร์ก ประวัติหรือการเข้าสู่ระบบ
- [PR 5](https://github.com/thanawutmalirum29-creator/WutOS/pull/5) รวมที่ `c34ab0b` หลัง [CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49243716684) ผ่าน [งานเผยแพร่](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49244497798) ใช้ไฟล์จาก [main build และ Android 15](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49243031988) ที่ `37fb55a` โดยตรง ดาวน์โหลด [APK และ checksum](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.1-dev.1) กลับมาเทียบกับ artifact 16730472302 ด้วย cmp ตรงทั้งสองไฟล์ `sha256sum -c`, zipalign และ apksigner v2/v3 ผ่าน Android 8+ target 36, dev.wut.os 0.1.1 (2)
- APK 170,585 ไบต์ SHA-256 `134b5bb1c3c51113775a6162eb09ed90fbbe1769307fd91cb94c4bca2e42bfac` ใบรับรองเฉพาะบิลด์ `07d37f52cc396fa989c06e7a3f956baee07e2c11c9ec4d0e05ee7ac2ef03cd95` ต่างจาก Alpha และไม่ใช่กุญแจถาวร
- Wut Browser รวม [PR 25](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) ที่ `73dca10` แล้ว ตรวจ `python3 keyboard/generate.py --check --browser ../Wut-Browser` ผ่านที่ Browser main `f38df59` มาตรฐาน 1.0.0 ตรวจไฟล์จาก `scripts/browser-release.py` ซ้ำเพราะต้นทางเปลี่ยนแล้ว รุ่นสาธารณะยังเป็น v0.2.0 code 11, APK 14,152,442 ไบต์ กุญแจเดิม ไม่มี VIEW/BROWSABLE
- ระบบเผยแพร่ Stable ใช้ [คู่มือกุญแจ](docs/signing.md) และ [APK Edition](BUILD.md) ทดสอบในเครื่องด้วยกุญแจชั่วคราวและ GitHub จำลอง ทั้งการคืนกุญแจ การลงนาม การปฏิเสธกุญแจผิด การขาด secret และ digest ผิดก่อนเผยแพร่ `WUT_UNSIGNED_ONLY=true bash scripts/verify.sh` ผ่าน lint 0 errors 4 warnings ยังไม่ได้สร้างกุญแจถาวรหรือเผยแพร่ Stable

## ผลหลังรวม PR 3

รวม [PR 3](https://github.com/thanawutmalirum29-creator/WutOS/pull/3) ที่ `e798e04` เข้า [main 03e3981](https://github.com/thanawutmalirum29-creator/WutOS/commit/03e39812deb05531885e9f18caaba062845b1230) ตรวจแล้วว่า tree ตรงกันทุกไฟล์

- [APK Edition](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49233768211) ผ่านบน API 35 ตรวจ 9 ภาพของ Home การค้นหา Lock, Sleep, Wake, AOD และการหยุดเมื่อเหลือ 15% ทดสอบ IME ข้ามแอปผ่านหลังพิมพ์ข้อมูลเตรียมผ่าน IME จริงและรอปุ่มนิ่ง คืนค่าแป้นเดิมครบ ทดสอบชุด IME ใหม่นี้ซ้ำบน API 26 ผ่าน [APK ทดสอบจาก PR](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49233768211/artifacts/16726435954) ตรง checksum `e9f374d0760cd4e02ee0a510ae0a63a5f249a5622a5b0fb48ce9a71126ad0b7c` และลายเซ็น v2/v3
- [Update Center บน API 35](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49233768179) ดาวน์โหลด v0.2.0 ผ่านแอปจริง ตรวจ 7 ภาพ ยกเลิกก่อนเข้าตั้งค่าและในหน้าติดตั้งของ Android แล้วตรวจว่าไม่มีแพ็กเกจ ใช้ไฟล์เดิมยืนยันติดตั้งได้ SHA-256 ตรงไฟล์สาธารณะ เปิดผ่าน Wut Home ได้ หน้าเว็บอยู่ระหว่างตรวจการเชื่อมต่อ ยังไม่ยืนยันการเล่นเกม บน API 26 กรณีเลขรุ่นเดียวกันแต่กุญแจ debug ศูนย์อัปเดตระงับการอัปเดตและเก็บแอปไว้
- [System Edition](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49233768165) ผ่านทั้งโมเดลและแพตช์ AOSP สองชุด ข้อจำกัดการบูตยังคงเดิม
- [Browser API 35](https://github.com/thanawutmalirum29-creator/Wut-Browser/actions/runs/49231581418/job/151459383580) ที่ `fae0810` ผ่าน 36 ข้อ ข้าม 2 ข้อเนื่องจากไม่มี MULTI_PROFILE ตรวจภาพและ XML อังกฤษและไทยครบทั้งหน้าเมนูและเครือข่าย ตรวจพบข้อความเครือข่ายภาษาละ 14 รายการ ไม่มีการเปลี่ยน proxy หรือส่งคำขอทดสอบ และคืน session เดิม

## หลักฐานระหว่างพัฒนา 0.1.1 · versionCode 2

เริ่มจาก WutOS `8df1834` สาขา `feat/keyboard-update-display` แอป `dev.wut.os` สำหรับ Android 8 ขึ้นไป ใช้แหล่งเดียวกับ WutHome ใน System Edition ดู [APK CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/workflows/apk.yml) แยกจาก [ไฟล์ที่เผยแพร่](https://github.com/thanawutmalirum29-creator/WutOS/releases) ถอดขั้นตอนที่เคยเผยแพร่ Alpha 1 ครั้งเดียวออกแล้ว

| สิ่งที่ตรวจ | ผลรอบพัฒนา 14 ธันวาคม 2026 |
| --- | --- |
| APK และการตั้งชื่อรุ่น | SDK 36, JDK 21, ลายเซ็นทดสอบ v2/v3, lint 0 errors 4 warnings ตามเดิม SHA-256 ของบิลด์ในเครื่อง `40a242c29b64c4f60fd28cb063f759a63408ff9c61c683a10cb1d48360e18212` ทดสอบแล้วว่าคำต่อท้าย -dev ทำให้ศูนย์อัปเดตปฏิเสธรุ่นของตัวเอง จึงใช้เลขสามส่วนและเพิ่มการตรวจ manifest จริง |
| Wut Keyboard | มาตรฐาน 1.0.0 ตรงกับ Browser ข้ามคลัง AVD 26 ผ่านการทดสอบ IME กับแอปแยก UID บนบิลด์ระหว่างพัฒนา ทั้งภาษาอังกฤษ เครื่องหมายประกอบภาษาไทย ลบซ้ำ ยกเลิกเมื่อแตะด้วยสองนิ้ว ซ่อนคลิปบอร์ดสำหรับ Password/PIN และคืนค่า IME เดิม |
| Lock, Sleep, Wake และ AOD | โมเดลผ่าน 10,000 รอบและกรณีแทรก การเข้า AOD หลังพักจอต้องเปิดเอง ตรวจแบตเตอรี่กับเวลาอีกครั้งเมื่อภาพจางลง ยกเลิกได้เมื่อกดเปิดจอ การกลับมาตอนหมดช่วงจะแสดงจอพัก |
| Update Center | กฎ 88 ข้อ เส้นทางอัปเกรดที่ยอมรับ 4 แบบ และการถ่ายโอนไฟล์ 8 กรณีผ่าน บนโฮสต์ส่ง Range จากไบต์ 524288 ได้ HTTP 206 และประกอบ APK ทางการ v0.2.0 ครบ 14,152,442 ไบต์ SHA-256 `d87b736c618b6b1652d6395db251668ebe73468d29fdc29a8b4c0a6ac3094517` ใบรับรองตรง Android 8 ตรวจไฟล์จริงและปฏิเสธแคชที่ถูกแก้ในแอปทดสอบ ยังต้องทดสอบเครือข่าย Android และการตัดสินใจของผู้ใช้ในหน้าติดตั้งจริง |
| System Edition | `repo init` ตรง manifest `8946a827cad2f74782fc4aa96ce9196e56a40d15` เห็น vendor/wutos ที่ฐานเดิม แพตช์ทั้งสองผ่านการใช้ซ้ำ ย้อนกลับ และปฏิเสธไฟล์ที่แก้เอง AAPT2 คอมไพล์ overlay ผ่าน เฟรมบูต 14 ภาพ โมเดล 10,000 รอบ ตรวจการเลือก IME และสคริปต์กับ ADB จำลองผ่าน 1 กรณีและปฏิเสธ 9 กรณีผิดปกติ ทดสอบ Kotlin บน JVM กับ Doze 16 สถานะจาก Android 17 และ callback จำลองแล้ว ยังไม่มีผล Soong, Dagger หรือภาพระบบบูตจริง เครื่องนี้ไม่มี KVM พื้นที่รวม 32 GB จำกัดหน่วยความจำ 16 GiB |

ทดสอบซ้ำด้วยบิลด์ 0.1.1 บน AVD 26 จากเครื่องข้างต้นแล้ว `scripts/smoke.py` ผ่านทั้ง Home, Settings, Lock, Sleep, AOD อัตโนมัติ ตัดที่ 15% และ Wake เวลา firstInstallTime คงเดิมเมื่อเปลี่ยนจากบิลด์ 1 ที่ลงนามด้วยกุญแจทดสอบในเครื่องเดียวกัน ชุด IME และ `WUT_TEST_BROWSER_DIR=build/browser-qa bash tests/tools/device/run.sh` ผ่าน รวมทั้งปฏิเสธแคชเสีย ไม่มีการอัปเกรดจาก Alpha 1 ข้ามกุญแจ

[PR 3](https://github.com/thanawutmalirum29-creator/WutOS/pull/3) รอบ `87d7916` ผ่าน [System Edition](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49232707276) และ [ตรวจ Browser เสถียร 0.2.0 เปิดผ่าน Home บน API 35](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49232707202) [งาน APK](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49232707217) ผ่าน build และการทดสอบหน้าจอครบ 9 ภาพ แต่ IME ไม่ผ่านการลบตัวแรก จึงปรับการเตรียมข้อมูลให้พิมพ์ผ่าน IME จริงและตรวจตำแหน่ง cursor กับปุ่มก่อนจำลองการแตะ ไม่ลดเกณฑ์การกดค้าง

### Wut Browser

[PR 25](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) รวมฐาน `558c798` แล้วเป็น `fae0810` [Android รอบเดิมครั้งที่ 2](https://github.com/thanawutmalirum29-creator/Wut-Browser/actions/runs/49225554999/attempts/2) ผ่าน API 35 จำนวน 36 ข้อ ข้าม 2 ข้อตามความสามารถ แต่ขั้นรวมหลักฐานหา source-2 ไม่พบ แก้การตรวจหลักฐานที่ GitHub ใช้ซ้ำพร้อมตรวจเวลาและตัวตนงาน ปรับการเลื่อนในหน้าทดสอบภาษา แก้การรับ URL ระหว่างร่างแท็บใหม่และกรณีพอร์ต HTTP ผลในเครื่องผ่าน 68 JVM tests, 60 tests ของสคริปต์, Gradle lint และ debug APK ทั้งสองชุด ผ่าน Web keyboard บน Chromium และ WebKit, unified tabs และ Cloud keyboard 5 กรณี (เฉพาะ fixture ในเครื่องใช้ WUT_TEST_NO_SANDBOX=1) ดู [Web CI](https://github.com/thanawutmalirum29-creator/Wut-Browser/actions/runs/49231581501) และ [Android CI บนโค้ดใหม่](https://github.com/thanawutmalirum29-creator/Wut-Browser/actions/runs/49231581418) บน AVD 26 แยก ทดสอบ APK debug ที่ fae0810 แล้ว Android resolve ลิงก์ http และ https ไปยัง .MainActivity เมื่อระบุแพ็กเกจ เปิดลิงก์ HTTPS เมื่อไม่มี WebView ได้ข้อความแนะนำการตั้งค่าและไม่พบ crash หรือ ANR ผลนี้ยังไม่ยืนยัน default role หรือการโหลดเว็บจริง ไฟล์สาธารณะ v0.2.0 code 11 ยังไม่มีการเปลี่ยนแปลงนี้

## หลักฐานการเผยแพร่ APK

[Alpha 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.0-alpha.1) เผยแพร่เมื่อ 14 ธันวาคม 2026 เวลา 06:32 UTC จาก [352b007](https://github.com/thanawutmalirum29-creator/WutOS/commit/352b0070311794d4b01483ba9493b1c374a2a31b) ซึ่งใช้ไฟล์ต้นฉบับชุดเดียวกับ PR 1 ที่ผ่านการตรวจ เมื่อดาวน์โหลดกลับมาตรวจ ไฟล์ APK และ checksum ตรงกับ artifact ที่ผ่านการทดสอบใน [งานบน main](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49227276769) ทุกไบต์

| รายการ | ผลที่ตรวจ |
| --- | --- |
| APK | 166,489 ไบต์ · Android 8 ขึ้นไป · target API 36 |
| SHA-256 ของ APK | `fff3d8ff5a50b70892955a4c9fbef579c409084b3329432004e8d496d8eaa827` |
| SHA-256 ของใบรับรองทดสอบ | `ce24c8f99509ba8229b9adae4c22988142d70a53e9a5ccddf380993949b25602` |
| Android Build Tools 36.0.0 | zipalign และ apksigner verify ผ่านทั้ง v2 และ v3 |
| Android 8 | ติดตั้งไฟล์จากหน้า Release บน AVD แยกต่างหาก ตรวจ versionCode 1 เปิด Home ค้นหาและเปิด Settings ตัวอย่าง Lock, Sleep, Wake, AOD การกลับ Home และค้นหาการตั้งค่าผ่าน |
| Android 15 | [ทดสอบ APK](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49226705413), [ตรวจ Browser 0.2.0 และเปิดจาก Home](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49226705407) ผ่าน |
| AOSP | [ตรวจโครงสร้างระบบบนโฮสต์](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49226705431) ผ่าน |
| Android 11 | AVD แบบจำลองด้วยซอฟต์แวร์ขาดบริการ input และ package หลังบูต การติดตั้งเริ่มไม่ได้ ตัดออกจากผลรับรอง |

ตรวจซ้ำบน Android 8 ด้วย APK ที่ดาวน์โหลดจาก Release เลือก Wut Keyboard ในแอปแก้ไขข้อความแยกต่างหาก กดค้างเลือกอักขระเพิ่ม เลื่อนเคอร์เซอร์ แทรกอักษร เลือกทั้งหมด คัดลอก วาง ลบค้าง และวางข้อความข้ามแอปลงใน Wut Settings ผ่าน คืนค่า IME เดิมแล้ว การเรียก am start -W ซ้ำขณะ Home อยู่ด้านหน้ารอเกินเวลาในรอบเสริม จึงดำเนินการผ่านหน้าจอที่เปิดอยู่ เมื่อติดตั้ง Browser ทดสอบที่มีรหัสแอปและเลขบิลด์ 11 ตรงกับรุ่นเสถียรแต่ใช้กุญแจคนละชุด แตะไอคอนแล้วศูนย์อัปเดตบล็อกแพ็กเกจตามที่กำหนด

**System Edition** ใช้ AOSP `android-17.0.0_r2` และผลิตภัณฑ์ `wutos_cf_x86_64_phone` ยังไม่มีหลักฐานสร้างหรือบูตอิมเมจ ต้องใช้เครื่องเฉพาะตาม [คู่มือ](docs/system.md) เครื่องพัฒนารอบนี้มีพื้นที่รวม 32 GB, RAM 16 GiB และไม่มี KVM

## หลักฐานจากรอบพัฒนา Alpha 1 ก่อนหน้า

| ส่วน | ผลที่ตรวจพบ |
| --- | --- |
| SDK 36 / JDK 21 | สร้างและตรวจลายเซ็น APK v2/v3 สำเร็จ lint รอบหลังเพิ่ม monochrome มี 0 errors, 4 warnings ทดสอบโมเดล Home, Keyboard, Display, Tools, Cloud และ Update ผ่าน รวมกรณีขัดจังหวะการเปลี่ยนสถานะ 10,000 รอบและนโยบายอัปเดต 63 ข้อกับ 4 เส้นทางอัปเกรด |
| Android 8 API 26 x86 | ติดตั้ง เปิด Home ค้นหาและเปิด Settings ของ Android เปิดตัวอย่าง Lock, Sleep, Wake, AOD ออกและค้นหาหมวดตั้งค่าสำเร็จ ทดสอบซ้ำหลังเลื่อนการสร้าง widget host ไปเมื่อจำเป็น [ภาพจาก AVD](docs/screens/) และ [เวลาที่วัด](benchmarks/README.md) |
| Wut Keyboard 1.0.0 | ใช้ IME จาก APK พิมพ์ “Wut ไทย” ในแอป Android แยกต่างหาก ตรวจว่าปุ่มคลิปบอร์ดหายเมื่อเลือกช่อง Password และ PIN และ PIN เปิดหน้าตัวเลข คืนค่า IME ของเครื่องทดสอบแล้ว |
| Files และ Performance | ผ่าน Android instrumentation ด้วย DocumentsProvider และไฟล์จำลอง รวมการคัดลอก ย้าย ชื่อซ้ำ การตรวจปลายทางล้มเหลว การเก็บต้นฉบับและหน้าวัดค่า |
| Wut Browser | ตรวจ SHA-256 และผู้ลงนามของไฟล์เสถียร 0.1.8, 0.1.9 และ 0.2.0 ติดตั้งทับด้วย ADB บน AVD จาก code 9 เป็น 10 แล้วเป็น 11 และอ่าน firstInstallTime เดิม ศูนย์อัปเดตอ่านรุ่นที่ติดตั้งได้ ทดสอบบน Android แล้วว่าปฏิเสธไฟล์รุ่นเดิม ยอมรับไฟล์ 0.2.0 ที่ลงนามถูกต้อง และลบไฟล์แคชที่เปลี่ยนไปหนึ่งไบต์ ส่วนการตรวจผ่านเครือข่ายใน AVD ยังไม่สำเร็จ ดู [ข้อจำกัด](KNOWN_ISSUES.md) |
| Browser PR 25 | ที่ 23fafc8 ตรวจไฟล์ที่สร้างจากมาตรฐานแป้นร่วม ผ่าน Gradle unit tests, assembleDebug, lintDebug, web build, keyboard, tabs และ Cloud keyboard tests ในพื้นที่ทำงาน ทดสอบโค้ดแอปของ 8dff3b0 ร่วมกับ 0.2.0 ผ่าน unit tests 67 รายการ, assembleDebug และ lintDebug บน Android 8 ทดสอบว่าแพ็กเกจพัฒนารับ intent ทั้ง HTTP และ HTTPS และให้คำแนะนำเมื่อ WebView ไม่พร้อม ดูผลรวมกับ main จาก [CI ของต้นทาง](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25/checks) |
| System Edition | ตรวจ manifest, แพตช์บนซอร์สที่ตรึง, overlay, เฟรมบูต 14 ภาพ, ตัวสังเกตสถานะจำลอง 10,000 รอบ, เงื่อนไขเลือก IME ครั้งแรกและการป้องกันรัน smoke กับเครื่องผิดเป้าหมาย |

เครื่อง API 26 มี WebView APK แต่ไม่มี provider ที่ Android เปิดใช้ได้ จึงพบการปิดตัวของ Browser 0.1.9 แก้ให้ไอคอน Wut Home ตรวจใบรับรองและ provider ก่อนเปิด และตรวจแล้วว่าแสดงทางไปตั้งค่า Android เมื่อใช้งานไม่ได้ รุ่น 0.2.0 ที่เผยแพร่ยังไม่รวม PR 25

[การตรวจ Browser บน Android 15](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49225761211) ที่ f5fddb0 ตรวจและเปิด APK ทางการ 0.2.0 จาก Wut Home ได้จริง แล้วกลับหน้าหลัก ไม่มี crash หรือ ANR ภาพแสดงหน้าเว็บกำลังตรวจการเชื่อมต่อ หลักฐานนี้ครอบคลุมการเริ่มแอปเท่านั้น

[การทดสอบ APK ก่อนหน้า](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49225143085) ผ่านบน API 35 รอบ f5fddb0 หมดเวลาที่การเปิด Home ครั้งแรก จึงย้ายการรอลงทะเบียน IME ไปก่อนเปิด Home ใช้ am start -W และให้ทดสอบซ้ำได้ครั้งเดียวเฉพาะเมื่อ launcher เดิมกลับมาอยู่ด้านหน้า พร้อมเก็บภาพเมื่อรอเกินเวลา การทดสอบซ้ำบน PR และ main ผ่านแล้ว การผ่านบน AVD ยังไม่ยืนยันฮาร์ดแวร์จริง การตรวจข้อมูลส่วนตัวระหว่างอัปเดต หรือ OTA
