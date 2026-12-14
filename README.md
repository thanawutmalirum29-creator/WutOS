# WutOS

WutOS พัฒนาโดย Wut มีสองสายงาน **APK Edition** เป็นแอป Home และแป้นพิมพ์สำหรับ Android 8 ขึ้นไป ส่วน **System Edition** เป็นโครงการ AOSP สำหรับเครื่องเสมือน Cuttlefish ที่ยังอยู่ระหว่างการพัฒนา

<p>
  <img width="23%" src="docs/screens/home.png" alt="Wut Home และไอคอนเปิดเบราว์เซอร์">
  <img width="23%" src="docs/screens/keyboard.png" alt="พิมพ์ Wut ไทย ด้วย Wut Keyboard ในแอปทดสอบ">
  <img width="23%" src="docs/screens/lock.png" alt="ตัวอย่างหน้าล็อกบนเครื่องที่ปลดล็อกแล้ว">
  <img width="23%" src="docs/screens/aod.png" alt="ตัวอย่าง AOD">
</p>

ภาพจากเครื่องจำลอง Android 8 ขนาด 360 × 640 พิกเซล

## ดาวน์โหลดรุ่นทดสอบ

[WutOS 0.1.1 APK Edition · Developer Preview 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.1-dev.1) · [ดาวน์โหลด APK ขนาด 170,585 ไบต์](https://github.com/thanawutmalirum29-creator/WutOS/releases/download/v0.1.1-dev.1/WutOS.apk) · [ไฟล์ SHA-256](https://github.com/thanawutmalirum29-creator/WutOS/releases/download/v0.1.1-dev.1/WutOS.apk.sha256)

Android 8 ขึ้นไป เลขบิลด์ 2 ใช้กุญแจทดสอบต่างจาก [Alpha 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.0-alpha.1) และรุ่น Stable ในอนาคต **ติดตั้งทับข้ามกุญแจไม่ได้** ใช้เครื่องทดสอบที่ว่าง หากต้องถอน WutOS ให้เปลี่ยน Home และแป้นพิมพ์กลับก่อน ข้อมูลภายใน WutOS จะหาย ไม่ต้องถอน Wut Browser ดู [หลักฐาน](PROJECT_STATE.md) และ [การลงนามรุ่นถัดไป](docs/signing.md)

## ซอร์ส 0.2.0 ระหว่างทดสอบ

เปิด [Wut Recents](docs/control.md) ผ่านไอคอนข้างช่องค้นหาหรือศูนย์ควบคุม เก็บเฉพาะประวัติที่เปิดผ่าน Home และล้างได้ในเครื่อง [สำรองการตั้งค่า](docs/settings-backup.md) ผ่านตัวเลือกไฟล์ของ Android เปิดแจ้งเตือนรุ่นใหม่ได้ใน [ศูนย์อัปเดต](docs/update.md) หลังเลือกตรวจอัตโนมัติ คุณเป็นผู้ยืนยันการติดตั้งแต่ละครั้ง คุณสมบัติเหล่านี้ต้องใช้บิลด์ใหม่กว่าไฟล์ 0.1.1 ด้านบน

ใน [System Edition](docs/system.md) สำหรับ Cuttlefish มี WutTasks แยกจาก Home เพื่อสลับงานและยืนยันก่อนลบ Task ของผู้ใช้ปัจจุบัน Android Quickstep ยังดูแลท่าทางและปุ่ม Overview อยู่ รอตรวจการบูตและ OTA บนเครื่องจำลองที่รองรับ KVM

## เริ่มทดสอบ APK Edition

1. ตรวจ SHA-256 ของ `WutOS.apk` เทียบกับไฟล์ที่แนบในรุ่นเดียวกัน บน Linux ดาวน์โหลดทั้งสองไฟล์ไว้ในโฟลเดอร์เดียวกันแล้วรัน `sha256sum -c WutOS.apk.sha256`
2. ยืนยันติดตั้งกับ Android เปิด Wut Home แล้วแตะค้นหาเพื่อเปิดแอป เริ่มใช้งานได้โดยไม่ต้องเปลี่ยนแอปหน้าหลัก หากต้องการใช้ทุกครั้งให้เลือก Wut Home ในการตั้งค่าแอปเริ่มต้นของ Android
3. เปิด Wut Settings เพื่อเลือกสี พื้นหลัง รูปแบบนาฬิกา และความเร็วการเคลื่อนไหว หากต้องการใช้ [Wut Keyboard](docs/keyboard.md) ในแอปอื่น ให้เปิดใช้และเลือกแป้นผ่าน Android
4. ใช้ไอคอน Browser เพื่อเปิด [Wut Browser](https://github.com/thanawutmalirum29-creator/Wut-Browser) หรือรับรุ่นเสถียรที่ลงนามโดยโครงการต้นทาง ตรวจเวอร์ชันและจัดการการดาวน์โหลดได้ที่ [ศูนย์อัปเดต](docs/update.md)
5. หากต้องการกลับไปใช้ของเดิม ให้เลือก Home และแป้นพิมพ์เดิมใน Android ก่อนปิดใช้งานแป้น Wut และถอนแอปทดสอบ

**การล็อกหน้าจอจริงยังอยู่กับ Android** ปุ่ม Sleep, Wake, Unlock และ AOD ใน [หน้าตัวอย่าง](docs/display.md) เปลี่ยนเฉพาะภาพของแอป การออกจากตัวอย่างไม่ล็อกเครื่อง ใช้ปุ่มเปิดปิดของเครื่องเมื่อต้องการล็อกจริง

## สำหรับผู้พัฒนา

- [สร้างและทดสอบ](BUILD.md) · [ผลที่ตรวจแล้ว](PROJECT_STATE.md) · [แผนทดสอบ](docs/qa.md) · [ข้อจำกัด](KNOWN_ISSUES.md)
- [สถาปัตยกรรม](ARCHITECTURE.md) · [Wut Files และ Performance](docs/tools.md) · [Wut Keyboard 1.0](keyboard/README.md) · [Wut Cloud](cloud/README.md) · [Cuttlefish](docs/system.md)
- [แผนพัฒนา](ROADMAP.md) · [งานลำดับถัดไป](NEXT_TASKS.md) · [สิ่งที่เปลี่ยนแปลง](CHANGELOG.md) · [วิธีรับช่วงงาน](HANDOFF.md)
