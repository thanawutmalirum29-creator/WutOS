# ส่งต่องาน · 14 ธันวาคม 2026

เริ่มจาก [สถานะและหลักฐาน](PROJECT_STATE.md), [ปัญหา](KNOWN_ISSUES.md), [งานถัดไป](NEXT_TASKS.md) และ [มาตรฐานสำหรับผู้พัฒนา](AGENTS.md) ใช้ WutOS และ Wut-Browser แยก checkout วางข้างกัน ตรวจ GitHub ก่อนแตะงานที่ผู้อื่นกำลังเผยแพร่

## หลังเผยแพร่ 0.1.1

[ดาวน์โหลด Developer Preview 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.1-dev.1) ได้แล้ว ดู [หลักฐานและ SHA](PROJECT_STATE.md) ห้ามเผยแพร่ทับแท็กเดิม ผู้พัฒนาเลือกแยกช่องทดลองและเตรียมกุญแจสำหรับรุ่นถัดไป ยังไม่มีการสร้างกุญแจจริง ทำตาม [ขั้นตอนบนเครื่องเจ้าของ](docs/signing.md) ก่อนเรียก APK Edition ด้วยเลขรุ่นบน main ตาม [BUILD](BUILD.md) อย่าส่งกุญแจหรือรหัสผ่านในแชต

Browser PR 25 รวมแล้ว แต่ APK เสถียร code 11 ยังไม่มีตัวรับลิงก์ทั่วไป ทดสอบ default role ด้วยรุ่นต้นทางที่รองรับเท่านั้น ผลติดตั้งและอัปเกรดของ PR 4 ครอบคลุมภาษาอังกฤษและตัวตนแพ็กเกจแล้ว ให้เน้นทดสอบข้อมูลอื่นและการสลับเครือข่ายต่อไป

## ประวัติรอบทดสอบ 0.1.1 เลขบิลด์ 2

รวม [PR 3](https://github.com/thanawutmalirum29-creator/WutOS/pull/3) เข้า main ที่ `03e3981` แล้ว การแก้ First delete ผ่านบน API 26 และ API 35 รวมทั้งการดาวน์โหลดและยืนยันติดตั้ง Browser จริงผ่าน [Update Center บน API 35](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49233768179) ตรวจผลรอบอัปเกรดแยกจากการติดตั้งครั้งแรก สาขา `test/browser-update-retention` ใช้ Browser 0.1.9 ที่ยืนยันแหล่งและกุญแจแล้ว เปลี่ยนภาษาไทยซึ่งเป็นค่าเริ่มต้นของแอปทั้งสองรุ่นเป็นภาษาอังกฤษ ทดสอบ Update all เทียบเวลาแรกติดตั้ง รหัสแอป SHA-256 และภาษาหลังเปิดใหม่ ดู [วิธีตรวจ](docs/update.md)

รอบนี้เริ่มที่ WutOS `8df1834` ดู [สถานะและผลทดสอบ](PROJECT_STATE.md) แยกบิลด์ทดสอบจาก Alpha 1 ที่เผยแพร่แล้ว บิลด์ทดสอบในแต่ละรอบ CI ใช้กุญแจชั่วคราว จึงห้ามนำไปแทนไฟล์ใน release หรือใช้ยืนยันการอัปเกรดข้ามกุญแจ

- ทดสอบ `python3 scripts/smoke.py build/WutOS.apk` บน AVD ภาษาอังกฤษที่ไม่มีข้อมูลส่วนตัว ดูภาพ `aod-settings`, `sleep-aod`, `aod-cutoff` ตรวจว่า Sleep เข้า AOD เมื่อเปิดตัวเลือกเท่านั้น เมื่อแบตเตอรี่เหลือ 15% ให้กลับไปจอพักและปลุกได้
- รัน `bash tests/ime/device/run.sh` ต่อ ทดสอบลบค้างและแตะหลายจุดในแอปอื่น ยืนยันว่าคืนค่าแป้นพิมพ์ครบ การทดสอบบน API 26 แก้การรีเซ็ต editor ตอนกดค้างและการอ่านหน้าต่าง IME เก่าของแอปทดสอบไปแล้ว
- ตรวจว่า Update Center ยึดรุ่นที่แสดงและสถานะติดตั้งเดิม ระหว่างเปลี่ยน Wi-Fi กลับจากการให้สิทธิ์ หรือทำ Update all ถ้าเปลี่ยนรุ่นต้องตัดสินใจใหม่ เก็บผลการยกเลิกและยืนยันติดตั้งบน Android ที่มีเครือข่ายใช้งานได้แยกจาก HTTP 206 บนโฮสต์
- รัน `bash system/tests/check_patches.sh` ก่อนสร้าง Android 17 ตรวจ Doze pulse และช่วงเปลี่ยนสถานะ แยกจากจอดับ ตรวจระดับแบตเตอรี่กับ PowerManager และยืนยันว่า SystemUI ไม่เริ่มใหม่ระหว่างทดสอบ ต้องใช้เครื่อง [Cuttlefish](docs/system.md) ที่ผ่าน preflight

[PR 3](https://github.com/thanawutmalirum29-creator/WutOS/pull/3) รอบ 87d7916 ผ่านการทดสอบอีมูเลเตอร์ Android 8 ในเครื่อง แต่ [API 35](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49232707217) ล้มเหลวที่ First delete หลังเปลี่ยนภาษา ตรวจผลบน commit ล่าสุดทั้ง IME และ [การติดตั้งผ่าน Update Center](docs/update.md) แยกจากผลทดสอบเปิด Browser หลังติดตั้งด้วย ADB เครื่องจำลองที่ใช้ทดสอบ Update Center ใน CI ต้องว่างและถูกทิ้งเมื่อจบงาน

## ประวัติการเผยแพร่ Alpha 1

WutOS PR 1 รวมเข้า main แล้วและ [เผยแพร่ Alpha 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.0-alpha.1) จาก 352b007 ขั้น build, Android 15 และ preview ของ [งาน 49227276769](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49227276769) ผ่านครบ ตรวจเทียบไฟล์เผยแพร่กับไฟล์จาก CI แล้ว ติดตั้งไฟล์ที่ดาวน์โหลดกลับมาบน AVD 26 ใหม่และรัน scripts/smoke.py ผ่าน ดูขนาดและรอยนิ้วมือที่ [สถานะโครงการ](PROJECT_STATE.md) ห้ามสร้างไฟล์คนละชุดมาทับแท็กนี้ ก่อนปล่อยรุ่นถัดไปให้กำหนดกุญแจระยะยาวและเลขบิลด์ใหม่ คงข้อมูล Wut Browser ไว้

การทดสอบเพิ่มเติมด้วย APK จาก Release บน Android 8 ผ่านทั้งการพิมพ์ในแอปอื่น กดค้าง เลื่อนเคอร์เซอร์ วางข้ามแอป และบล็อก Browser ที่ใช้กุญแจต่างจากต้นทางแม้เลขรุ่นตรงกัน คืนค่า IME เดิมแล้ว ยังต้องทดสอบการดาวน์โหลดและยืนยันติดตั้งในศูนย์อัปเดตผ่านเครือข่ายจริง

## การเชื่อมต่อ Browser

[PR 25](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) แก้การเลื่อนหน้าภาษาและงานตรวจหลักฐานหลังรันซ้ำที่ `fae0810` ดู [Android CI](https://github.com/thanawutmalirum29-creator/Wut-Browser/actions/runs/49231581418) และ [Web CI](https://github.com/thanawutmalirum29-creator/Wut-Browser/actions/runs/49231581501) แทนการสั่งรันรอบเก่าอีกครั้ง ตรวจทั้งภาพสองภาษาและผลรวมก่อนยืนยันผล อัปเดต WutOS ผ่าน stable APK ทางการเท่านั้น ต้องรอรุ่นที่ลงนามด้วยใบรับรองเดิมและมีเลขบิลด์มากกว่า 11 ก่อนยืนยันบทบาท default browser และข้อมูลผู้ใช้หลังอัปเกรด

## สาขาและแหล่งอ้างอิง

- WutOS ใช้ [feat/wutos-foundation → main](https://github.com/thanawutmalirum29-creator/WutOS/pull/1) ดูผลทั้ง APK Edition, System Edition และ Browser stable compatibility ตรวจ workflow ของ main ด้วย การเผยแพร่ต้องมี APK และ checksum ของไฟล์ที่ผ่าน emulator ในรอบเดียวกัน
- Wut Browser ใช้ [feat/wut-keyboard-standard → main](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) เพิ่มการรับลิงก์ http/https และการขอสิทธิ์ default ผ่าน Android ผังกลาง Wut Keyboard 1.0.0 อ้างอิงแป้นเดิมที่ c6ac4e9 รักษาการแก้ไขใน 0.1.9 ตรวจร่วมกับงาน 0.2.0 ของต้นทางก่อนส่งต่อ ดู [ขั้นตอนเผยแพร่ต้นทาง](https://github.com/thanawutmalirum29-creator/Wut-Browser/blob/main/docs/RELEASE_PIPELINE.md) โดยเฉพาะกรณีมี draft หรือรอ recovery ของ SHA อื่น
- แก้ผังและเวลาที่ [standard.json](keyboard/standard.json) เพิ่มเลขรุ่นแล้วใช้ [generate.py](keyboard/README.md) สร้าง bindings ทั้ง IME, Compose และ JS ส่วนการวาดและการติดต่อ editor เป็นหน้าที่ของแต่ละแพลตฟอร์ม ห้ามแก้เฉพาะไฟล์ที่สร้างขึ้นหรือคัดลอก Browser มาเก็บเอง

รุ่นต้นทาง 0.2.0 ออกแล้วบน [GitHub Releases](https://github.com/thanawutmalirum29-creator/Wut-Browser/releases/tag/v0.2.0) ตัวตรวจอิสระยืนยัน code 11 กับลายเซ็นเดิม ตรวจการเปิด Browser บน AVD ที่มี WebView พร้อมใช้ด้วย scripts/browser-smoke.py และตรวจข้อความเมื่อไม่มี provider แยกกัน อย่านับการเรียก activity เพียงอย่างเดียวเป็นการเริ่มแอปสำเร็จ

การตรวจล่าสุดบน AVD 26 ตั้งบทบาท Home แล้วกดปุ่ม Home จาก Settings ของ Android สำเร็จ ตรวจการจัดวางแนวนอนและตัวอักษร 200% ในภาพ [เครื่องทดสอบ](docs/screens/) ใช้แอป Wut Browser 0.2.0 ตรวจ package signer จริงและปฏิเสธไฟล์เสียแล้ว การตรวจบน AVD 35 เปิด Browser ผ่านไอคอนได้ รอบปรับ layout และจังหวะเปิด Home ผ่าน CI แล้ว

## ตรวจซ้ำจาก WutOS

```bash
git status -sb
git log -3 --oneline
git -C ../Wut-Browser status -sb
python3 keyboard/generate.py --check --browser ../Wut-Browser
bash scripts/verify.sh
bash system/check.sh
bash system/tests/check_patches.sh
adb devices -l
```

เมื่อเลือก AVD ทดสอบแล้ว ทำตาม [BUILD.md](BUILD.md) และ [QA](docs/qa.md) ใช้ `WUT_SMOKE_TIMEOUT=180` เมื่อไม่มี KVM หลังติดตั้งให้รอจน Android ลงทะเบียน IME แล้ว ตรวจ [ไฟล์รุ่นเสถียรบน Android](docs/update.md) ด้วย WUT_TEST_BROWSER_DIR ภายใน fixture ชั่วคราว เก็บผลแยกจากการติดตั้งผ่านหน้าจอยืนยันของ Android

เมื่อต้องทดสอบระบบจริง ให้ใช้ Linux x86_64 ที่ผ่าน preflight ของ [Cuttlefish](docs/system.md) เก็บ manifest ที่ resolve แล้วกับ log และ hash อิมเมจ ถ้ายังบูตไม่ได้ให้ระบุขั้นที่หยุด ห้ามนำตัวอย่าง AOD ใน APK มาแทนผล Doze หรือใช้ไฟล์เครื่องจำลองกับโทรศัพท์จริง อัปเดตเอกสารสถานะและไฟล์นี้ก่อนจบรอบถัดไป
