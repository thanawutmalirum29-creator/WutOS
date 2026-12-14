# สำรองและกู้คืนการตั้งค่า WutOS

## ก่อนย้ายจาก Alpha หรือ 0.1.1 Developer Preview 1

ไฟล์ที่เผยแพร่สองรุ่นนี้ยังไม่มีเมนูส่งออกและใช้กุญแจทดสอบต่างกัน Android ป้องกันการติดตั้งทับข้ามกุญแจและแยกข้อมูลของแต่ละแอป รุ่นใหม่จึงดึงข้อมูลของรุ่นเก่าหลังถอนการติดตั้งไม่ได้

1. เก็บแอปเดิมไว้จนกว่าจะมี APK ใหม่ที่ตรวจสอบได้ ใช้เวลาไม่กี่นาทีจดลำดับแอปที่ปักหมุด ชื่อโฟลเดอร์ แอปในแต่ละโฟลเดอร์ และวิดเจ็ต
2. จดโหมดสี ภาพพื้นหลัง การเรียงแอป ระดับประสิทธิภาพ ค่าตัวอย่างหน้าจอล็อกและ AOD รวมถึงธีม ความสูง เสียง และการสั่นของ Wut Keyboard เก็บบันทึกไว้ส่วนตัว ระวังข้อมูลอื่นในภาพหน้าจอ
3. ตรวจว่าเปิดใช้แป้นพิมพ์อื่นและเปลี่ยน Home กับแป้นพิมพ์เริ่มต้นกลับไปใช้ของระบบได้จริง เมื่อพร้อมยอมรับว่าข้อมูลภายใน WutOS เดิมจะหาย จึงถอนเฉพาะ WutOS **เก็บ Wut Browser ไว้**
4. ติดตั้งไฟล์ใหม่จากช่องทางที่ยืนยันแล้ว ตั้งค่าตามบันทึก แล้วสำรองไว้สำหรับครั้งต่อไป

การอัปเดตทับที่ใช้รหัสแอปและกุญแจเดิมพร้อมเลขบิลด์ที่สูงขึ้นตามปกติจะเก็บข้อมูลเดิมไว้ ไม่ต้องถอนแอปหรือนำเข้าไฟล์ทุกครั้ง

## รุ่นที่มีเมนูสำรองข้อมูล

1. เปิด **การตั้งค่า Wut → สำรองและกู้คืนการตั้งค่า → ส่งออกการตั้งค่า** เลือกสร้างไฟล์ใหม่บนเครื่องในโฟลเดอร์ส่วนตัวนอกพื้นที่ของแอป เช่น Documents รอข้อความ **บันทึกและตรวจสอบไฟล์สำรองแล้ว** ก่อนย้ายเครื่องหรือถอนแอป ถ้าพบข้อผิดพลาด ให้เก็บแอปเดิมไว้และลองอีกไฟล์
2. ไฟล์ `WutOS-settings.txt` มีชื่อโฟลเดอร์และชื่อส่วนประกอบของแอปที่ปักหมุดหรือจัดกลุ่ม **ไม่มีการเข้ารหัส** เก็บรักษาเหมือนข้อมูลส่วนตัว ห้ามแนบไฟล์กับรายงานบั๊กหรือส่งผ่านแชต หากย้ายเครื่อง ให้คัดลอกไฟล์ผ่านช่องทางส่วนตัวโดยไม่เปิดแก้ไข
3. ที่เครื่องปลายทาง สำรองการตั้งค่าปัจจุบันเป็นอีกไฟล์ก่อน แล้วเปิดเมนูเดิม เลือก **นำเข้าการตั้งค่า** เลือกไฟล์ที่สร้างเอง ตรวจจำนวนโฟลเดอร์และคำเตือน แตะ **แทนที่การตั้งค่า** เพื่อยืนยัน หรือ **ยกเลิก** เพื่อเก็บค่าเดิม หากมีการแจ้งว่าบันทึกไม่ครบ ให้ตรวจพื้นที่ว่างและค่าที่ใช้อยู่ แล้วกู้คืนจากไฟล์ที่เก็บไว้
4. กลับหน้าหลักแล้วเปิดแป้นพิมพ์ใหม่ ตรวจค่าที่กู้คืน ทางลัดจะแสดงเฉพาะแอปที่ตัวเรียกใช้ของ Android มองเห็น อาจต้องติดตั้งแอปที่ขาดหรือปักหมุดใหม่หากแอปเปลี่ยนชื่อส่วนประกอบ

| กู้คืนจากไฟล์ได้ | เลือกใหม่เองหากย้ายเครื่องหรือติดตั้งใหม่ |
| --- | --- |
| ลำดับแอปที่ปักหมุด ชื่อและสมาชิกโฟลเดอร์ โหมดสี สีตามระบบ ภาพพื้นหลัง การเรียงแอป โหมดประสิทธิภาพ | วิดเจ็ต แอปเริ่มต้น สิทธิ์ และโฟลเดอร์ที่อนุญาตให้เข้าถึง |
| รูปลักษณ์และท่าทางในตัวอย่างหน้าจอล็อก การเคลื่อนไหวและ AOD จำลอง | การตรวจอัปเดตเบื้องหลัง การดาวน์โหลดและการแจ้งเตือน |
| ธีม ความสูง เสียงและการสั่นของ Wut Keyboard | การเปิดใช้และเลือกแป้นพิมพ์เริ่มต้น |

ไฟล์ไม่รวมประวัติแอป ข้อมูลที่พิมพ์ คลิปบอร์ด ข้อมูลยืนยันตัวตน หรือข้อมูลของ Wut Browser การกู้คืนไม่มีสิทธิ์แก้การล็อกเครื่องของ Android

## Format and verification

Version 1 uses an ordered UTF-8 allowlist with a SHA-256 checksum. This detects corruption. Anyone with the file can recompute the checksum, so import only your own backup. The maximum size is 256 KiB, with up to 128 folders and 512 unique app components per folder. The dock preserves the distinction between automatic suggestions and explicitly removing every pin. A malformed, oversized or unsupported document fails before any write. Confirmation applies the parsed snapshot even if a provider changes its file afterward. Folder IDs are regenerated locally. No URI grant is retained.

Home and the keyboard have separate preference files. Android commits them independently. On a reported failure WutOS attempts to restore the previous entries. A process or storage failure between commits can leave a partial restore. Keep both backups until you have verified the result.

- Run `bash scripts/test.sh` for round trips, default handling, exclusions and malformed documents, including correctly checksummed invalid values.
- Run `bash tests/tools/device/run.sh` on a disposable emulator for the isolated DocumentsProvider and production UI. It exercises read-back verification, cancel, replacement after the file changes, Thai folder names, missing defaults, retained widget and update choices, and refusal of corrupt input. It injects picker results, so test the real Android picker separately.
- On a clean test profile, repeat export and restore in Thai and English with TalkBack, large text, rotation during review, a denied grant and a full destination. Check dock order and folder visibility on returning to Home. Verify the keyboard on the next editor and check that no automatic update or Android role was enabled.
