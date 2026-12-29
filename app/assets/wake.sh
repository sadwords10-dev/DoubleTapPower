# MODE = on | off | boot | report. Only touches files whose exact names are known wake-gesture switches.
[ "$(id -u)" = 0 ] || { echo "Not root"; exit 1; }
V=1; [ "$MODE" = off ] && V=0
echo "Phone: $(getprop ro.product.manufacturer) $(getprop ro.product.model) ($(getprop ro.product.device))"
echo "Android $(getprop ro.build.version.release), SDK $(getprop ro.build.version.sdk), $(getprop ro.board.platform), kernel $(uname -r)"
[ "$MODE" = report ] || settings put secure double_tap_to_wake $V

FOUND=0
nodes() {
  for f in /proc/touchpanel/double_tap_enable /proc/touchpanel/double_tap /proc/tp_gesture /proc/nvt_wake_gesture \
    /sys/touchpanel/double_tap /sys/android_touch/doubletap2wake /sys/android_touch/doubletap_wake; do
    [ -f $f ] && echo $f
  done
  find /sys/devices /sys/class /sys/module /sys/kernel/touchpanel /sys/touchpanel /sys/android_touch -type f \
    \( -name doubletap2wake -o -name doubletap_wake -o -name double_tap_enable -o -name double_tap -o -name dt2w \
    -o -name dt2w_enable -o -name tap2wake -o -name tap_to_wake -o -name wake_gesture -o -name gesture_on \
    -o -name fts_gesture_mode -o -name double_click_wake \) 2>/dev/null
}
echo "--- Wake gesture switches"
for f in $(nodes | sort -u); do
  FOUND=1
  old=$(head -c 80 $f 2>/dev/null | tr '\n' ' ')
  if [ "$MODE" = report ]; then echo "$f = $old"; else
    ( echo $V > $f ) 2>/dev/null && r=ok || r=refused
    echo "$f: $old-> $(head -c 80 $f 2>/dev/null | tr '\n' ' ')($r)"
  fi
done
T=/sys/class/sec/tsp
if [ -e $T/cmd ] && grep -q aot_enable $T/cmd_list 2>/dev/null; then
  FOUND=1
  if [ "$MODE" = report ]; then echo "$T/cmd supports aot_enable"; else
    echo "aot_enable,$V" > $T/cmd; echo "$T/cmd: $(cat $T/cmd_result 2>/dev/null)"
  fi
fi
[ $FOUND = 0 ] && echo "None found. If double tap to turn on does not work, use Black screen mode."
echo "--- Android wake support"
dumpsys power | grep -iE 'DoubleTapWake' || echo "no information"
echo "double_tap_to_wake=$(settings get secure double_tap_to_wake)"
if [ "$MODE" = report ]; then
  echo "--- Input devices"; grep '^N:' /proc/bus/input/devices
  echo "--- Files mentioning gestures"
  { ls -d /proc/*gesture* /proc/touchpanel/* /proc/tp* 2>/dev/null; find /sys/devices /sys/class -type f -iname '*gesture*' 2>/dev/null; } | head -40
fi
exit 0
