[ "$KSU" = true ] || abort "Install with YukiSU or KernelSU"
apk="$MODPATH/system/system_ext/app/ABKFido/ABKFido.apk"
[ -s "$apk" ] || abort "Missing ABKFido.apk"
set_perm_recursive "$MODPATH/system" 0 0 0755 0644
ui_print "ABK FIDO requires a signed APK and system_ext module mounting."
