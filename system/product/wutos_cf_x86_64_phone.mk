# Keep the virtual board, HALs, SELinux policy, AVB, SystemUI and Quickstep Recents.
$(call inherit-product, device/google/cuttlefish/vsoc_x86_64/phone/aosp_cf.mk)

PRODUCT_NAME := wutos_cf_x86_64_phone
PRODUCT_BRAND := WutOS
PRODUCT_MANUFACTURER := Wut
PRODUCT_MODEL := WutOS Cuttlefish x86_64

PRODUCT_PACKAGES += WutHome WutTasks WutBrowser WutBootAnimation WutBootAnimationDark
PRODUCT_PACKAGE_OVERLAYS += vendor/wutos/system/overlay
