adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
adb shell am instrument -w de.healthbuddy.app.test/androidx.test.runner.AndroidJUnitRunner | tee inst.txt
adb logcat -d -s PROBE:I > probe.txt; cat probe.txt
python3 - <<'P'
t=open('inst.txt').read()[-1500:]+'\n'+'\n'.join(l.split('PROBE   : ')[-1] for l in open('probe.txt').read().splitlines())
for i in range(0,len(t),3500): print('::notice title=Probe%d::'%(i//3500)+t[i:i+3500].replace('%','%25').replace('\n','%0A'))
P
