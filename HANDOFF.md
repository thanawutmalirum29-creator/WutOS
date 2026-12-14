# ส่งต่องาน · 14 ธันวาคม 2026

เริ่มจาก [สถานะและหลักฐาน](PROJECT_STATE.md), [ปัญหา](KNOWN_ISSUES.md), [งานถัดไป](NEXT_TASKS.md) และ [มาตรฐานสำหรับผู้พัฒนา](AGENTS.md) ใช้ WutOS และ Wut-Browser แยก checkout วางข้างกัน ตรวจ GitHub ก่อนแตะงานที่ผู้อื่นกำลังเผยแพร่

## ผลส่งมอบรอบนี้

WutOS PR 1 รวมเข้า main แล้วและ [เผยแพร่ Alpha 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.0-alpha.1) จาก 352b007 ขั้น build, Android 15 และ preview ของ [งาน 49227276769](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49227276769) ผ่านครบ ตรวจเทียบไฟล์เผยแพร่กับไฟล์จาก CI แล้ว ติดตั้งไฟล์ที่ดาวน์โหลดกลับมาบน AVD 26 ใหม่และรัน scripts/smoke.py ผ่าน ดูขนาดและรอยนิ้วมือที่ [สถานะโครงการ](PROJECT_STATE.md) ห้ามสร้างไฟล์คนละชุดมาทับแท็กนี้ ก่อนปล่อยรุ่นถัดไปให้กำหนดกุญแจระยะยาวและเลขบิลด์ใหม่ คงข้อมูล Wut Browser ไว้

การทดสอบเพิ่มเติมด้วย APK จาก Release บน Android 8 ผ่านทั้งการพิมพ์ในแอปอื่น กดค้าง เลื่อนเคอร์เซอร์ วางข้ามแอป และบล็อก Browser ที่ใช้กุญแจต่างจากต้นทางแม้เลขรุ่นตรงกัน คืนค่า IME เดิมแล้ว ยังต้องทดสอบการดาวน์โหลดและยืนยันติดตั้งในศูนย์อัปเดตผ่านเครือข่ายจริง

## งาน Browser ที่ต้องตรวจต่อ

โค้ดอยู่บน GitHub สาขา `feat/wut-keyboard-standard` ที่ 8dff3b0 ใน [PR 25](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) ทดสอบร่วมกับ 0.2.0 ในเครื่องผ่าน 67 รายการและ Web CI ผ่านแล้ว ตรวจสถานะล่าสุดของ [Android CI](https://github.com/thanawutmalirum29-creator/Wut-Browser/actions/runs/49225554999) ก่อนรวม รอบแรก API 35 เลื่อนไม่ถึงคำอธิบายเครือข่ายใน LocalizationDeviceTest ให้ตรวจผลรอบซ้ำและหลักฐานจากหน้าจอ ห้ามข้ามข้อทดสอบ รุ่นเสถียร 0.2.0 ยังไม่มีตัวรับลิงก์ ต้องใช้รุ่นทางการที่รวม PR 25 ลงนามด้วยใบรับรองเดิมและเลขบิลด์มากกว่า 11 เพื่อยืนยัน default browser บนเครื่องจริง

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
adb devices -l
```

เมื่อเลือก AVD ทดสอบแล้ว ทำตาม [BUILD.md](BUILD.md) และ [QA](docs/qa.md) ใช้ `WUT_SMOKE_TIMEOUT=180` เมื่อไม่มี KVM หลังติดตั้งให้รอจน Android ลงทะเบียน IME แล้ว ตรวจ [ไฟล์รุ่นเสถียรบน Android](docs/update.md) ด้วย WUT_TEST_BROWSER_DIR ภายใน fixture ชั่วคราว เก็บผลแยกจากการติดตั้งผ่านหน้าจอยืนยันของ Android

เมื่อต้องทดสอบระบบจริง ให้ใช้ Linux x86_64 ที่ผ่าน preflight ของ [Cuttlefish](docs/system.md) เก็บ manifest ที่ resolve แล้วกับ log และ hash อิมเมจ ถ้ายังบูตไม่ได้ให้ระบุขั้นที่หยุด ห้ามนำตัวอย่าง AOD ใน APK มาแทนผล Doze หรือใช้ไฟล์เครื่องจำลองกับโทรศัพท์จริง อัปเดตเอกสารสถานะและไฟล์นี้ก่อนจบรอบถัดไป
