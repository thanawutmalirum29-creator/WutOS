# ส่งต่องาน · 14 ธันวาคม 2026

เริ่มจาก [สถานะและหลักฐาน](PROJECT_STATE.md), [ปัญหา](KNOWN_ISSUES.md), [งานถัดไป](NEXT_TASKS.md) และ [มาตรฐานสำหรับผู้พัฒนา](AGENTS.md) ใช้ WutOS และ Wut-Browser แยก checkout วางข้างกัน ตรวจ GitHub ก่อนแตะงานที่ผู้อื่นกำลังเผยแพร่

## สาขาและแหล่งอ้างอิง

- WutOS ใช้ [feat/wutos-foundation → main](https://github.com/thanawutmalirum29-creator/WutOS/pull/1) ดูผลทั้ง APK Edition, System Edition และ Browser stable compatibility ถ้า merge แล้วให้ตรวจ workflow ของ main ด้วย การเผยแพร่ต้องมี APK และ checksum ของไฟล์ที่ผ่าน emulator ในรอบเดียวกัน
- Wut Browser ใช้ [feat/wut-keyboard-standard → main](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) เพิ่มการรับลิงก์ http/https และการขอสิทธิ์ default ผ่าน Android ผังกลาง Wut Keyboard 1.0.0 อ้างอิงแป้นเดิมที่ c6ac4e9 รักษาการแก้ไขใน 0.1.9 ตรวจร่วมกับงาน 0.2.0 ของต้นทางก่อนส่งต่อ ดู [ขั้นตอนเผยแพร่ต้นทาง](https://github.com/thanawutmalirum29-creator/Wut-Browser/blob/main/docs/RELEASE_PIPELINE.md) โดยเฉพาะกรณีมี draft หรือรอ recovery ของ SHA อื่น
- แก้ผังและเวลาที่ [standard.json](keyboard/standard.json) เพิ่มเลขรุ่นแล้วใช้ [generate.py](keyboard/README.md) สร้าง bindings ทั้ง IME, Compose และ JS ส่วนการวาดและการติดต่อ editor เป็นหน้าที่ของแต่ละแพลตฟอร์ม ห้ามแก้เฉพาะไฟล์ที่สร้างขึ้นหรือคัดลอก Browser มาเก็บเอง

รุ่นต้นทาง 0.2.0 ออกแล้วบน [GitHub Releases](https://github.com/thanawutmalirum29-creator/Wut-Browser/releases/tag/v0.2.0) ตัวตรวจอิสระยืนยัน code 11 กับลายเซ็นเดิม ตรวจการเปิด Browser บน AVD ที่มี WebView พร้อมใช้ด้วย scripts/browser-smoke.py และตรวจข้อความเมื่อไม่มี provider แยกกัน อย่านับการเรียก activity เพียงอย่างเดียวเป็นการเริ่มแอปสำเร็จ

การตรวจล่าสุดบน AVD 26 ตั้งบทบาท Home แล้วกดปุ่ม Home จาก Settings ของ Android สำเร็จ ตรวจการจัดวางแนวนอนและตัวอักษร 200% ในภาพ [เครื่องทดสอบ](docs/screens/) ใช้แอป Wut Browser 0.2.0 ตรวจ package signer จริงและปฏิเสธไฟล์เสียแล้ว การตรวจบน AVD 35 เปิด Browser ผ่านไอคอนได้ ให้ตรวจ CI รอบหลังปรับ layout และจังหวะเปิด Home ก่อน release

## ตรวจซ้ำจาก WutOS

```bash
git status -sb
git log -3 --oneline
git -C ../Wut-Browser status -sb
python3 keyboard/generate.py --check --browser ../Wut-Browser
bash scripts/verify.sh
bash system/check.sh
adb devices -l
```

เมื่อเลือก AVD ทดสอบแล้ว ทำตาม [BUILD.md](BUILD.md) และ [QA](docs/qa.md) ใช้ `WUT_SMOKE_TIMEOUT=180` เมื่อไม่มี KVM หลังติดตั้งให้รอจน Android ลงทะเบียน IME แล้ว ตรวจ [ไฟล์รุ่นเสถียรบน Android](docs/update.md) ด้วย WUT_TEST_BROWSER_DIR ภายใน fixture ชั่วคราว เก็บผลแยกจากการติดตั้งผ่านหน้าจอยืนยันของ Android

เมื่อต้องทดสอบระบบจริง ให้ใช้ Linux x86_64 ที่ผ่าน preflight ของ [Cuttlefish](docs/system.md) เก็บ manifest ที่ resolve แล้วกับ log และ hash อิมเมจ ถ้ายังบูตไม่ได้ให้ระบุขั้นที่หยุด ห้ามนำตัวอย่าง AOD ใน APK มาแทนผล Doze หรือใช้ไฟล์เครื่องจำลองกับโทรศัพท์จริง อัปเดตเอกสารสถานะและไฟล์นี้ก่อนจบรอบถัดไป
