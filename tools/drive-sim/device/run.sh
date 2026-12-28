# Runs on the emulator, as root: run.sh <name> <longest, ms>. Places the maps, plays the route and takes pictures of the sign.
T=/data/local/tmp/sim
O=$T/$1
P=com.zkerhub.link
D=/data/data/$P
rm -rf $O
mkdir -p $O
chmod 777 $T $O
am force-stop $P
rm -rf $D/files/maps
mkdir -p $D/files/maps $D/shared_prefs
cp -r $T/maps/. $D/files/maps/
cp $T/prefs.xml $D/shared_prefs/speed_limit.xml
U=$(stat -c %u $D)
chown -R $U:$U $D/files $D/shared_prefs
restorecon -R $D
input keyevent KEYCODE_HOME
i=0
while [ $i -lt 24 ]; do
  [ "$(cut -d. -f1 /proc/loadavg)" -lt 4 ] && break
  sleep 5
  i=$((i+1))
done
logcat -c
CLASSPATH=$T/play.zip su 1000 app_process / Play $T/route.csv > $O/play.log 2>&1 &
i=0
while ! grep -q '^t0' $O/play.log && [ $i -lt 30 ]; do sleep 1; i=$((i+1)); done
T0=$(grep '^t0' $O/play.log | cut -d' ' -f2)
[ -z "$T0" ] && { echo "NO GPS" >> $O/log.txt; echo done >> $O/log.txt; exit 1; }
sleep 2
am start -W -n $P/.app.SpeedLimitActivity | grep Total >> $O/log.txt
# The screen's size, from the header of a raw picture; the sign is in the rows kept
set -- $1 $2 $(screencap 2>/dev/null | head -c 8 | od -An -tu4)
W=$3
H=$4
R0=$((H*3/8))
R1=$((H*6/10))
echo $W > $O/width
HEAD=$((16+R1*W*4))
LEN=$(((R1-R0)*W*4))
alive() { dumpsys activity services $P | grep -q 'ServiceRecord.*DriveService'; }
home=0
map=
while ! grep -qE '^end|Exception|Error' $O/play.log; do
  N=$(( $(date +%s%3N) - T0 ))
  [ $N -gt $2 ] && break
  # The map the app has chosen, as it stores it
  now=$(grep -o 'name="map_active_id">[^<]*' $D/shared_prefs/speed_limit.xml 2>/dev/null | cut -d'>' -f2)
  [ -n "$now" ] && [ "$now" != "$map" ] && { map=$now; echo "map $map $N" >> $O/log.txt; }
  screencap 2>/dev/null | head -c $HEAD | tail -c $LEN | gzip -1 > $O/$N.gz
  if [ $home = 0 ] && [ $N -gt 18000 ]; then
    home=1
    input keyevent KEYCODE_HOME
    alive || { echo "NO DRIVE" >> $O/log.txt; screencap -p $O/nodrive.png; break; }
  fi
  sleep 1
done
alive && echo "drive still running" >> $O/log.txt
logcat -d | grep -E "ANR in $P|Process: $P" | cut -c1-200 > $O/logcat.txt
pkill -f '[P]lay /data'
echo done >> $O/log.txt
