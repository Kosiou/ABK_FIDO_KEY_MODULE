#!/usr/bin/env bash
# Standalone GKI tree with YukiSU loaded separately. Policy lives in the ZIP.
set -euo pipefail
MODULE_DIR="$(cd "$(dirname "$0")/.." && pwd)"
ABK_COMMON_DIR="$(cd "${1:?expected GKI source directory}" && pwd)"
DEFCONFIG="$ABK_COMMON_DIR/arch/arm64/configs/gki_defconfig"
source "$MODULE_DIR/scripts/libabk.sh"
source "$MODULE_DIR/scripts/abk_fido_setup.sh"

abk_require_file "$DEFCONFIG"
abk_fido_install_kernel_files
abk_fido_patch_usb_gadget
abk_enable_config CONFIG_USB_GADGET
abk_enable_config CONFIG_USB_CONFIGFS
abk_fido_enable_config
