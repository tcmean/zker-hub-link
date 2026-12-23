import android.content.Context;
import android.location.Location;
import android.location.LocationManager;
import android.os.Looper;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

/** Test tool: plays lat,lon,speed,bearing lines into Android's GPS test provider, one a second. */
public class Play {
    public static void main(String[] a) throws Exception {
        Looper.prepareMainLooper();
        Class<?> at = Class.forName("android.app.ActivityThread");
        Object thread = at.getMethod("systemMain").invoke(null);
        Context c = (Context) at.getMethod("getSystemContext").invoke(thread);
        LocationManager m = (LocationManager) c.getSystemService("location");
        String p = "gps";
        try {
            m.removeTestProvider(p);
        } catch (Exception e) {
            // none left over
        }
        m.addTestProvider(p, false, false, false, false, true, true, true, 1, 1);
        m.setTestProviderEnabled(p, true);
        List<String> lines = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new FileReader(a[0]))) {
            for (String s; (s = r.readLine()) != null;) {
                lines.add(s);
            }
        }
        long start = SystemClock.elapsedRealtime();
        System.out.println("t0 " + System.currentTimeMillis());
        for (int i = 0; i < lines.size(); i++) {
            String[] f = lines.get(i).split(",");
            Location x = new Location(p);
            x.setLatitude(Double.parseDouble(f[0]));
            x.setLongitude(Double.parseDouble(f[1]));
            x.setSpeed(Float.parseFloat(f[2]));
            x.setBearing(Float.parseFloat(f[3]));
            x.setAccuracy(4);
            x.setBearingAccuracyDegrees(3);
            x.setSpeedAccuracyMetersPerSecond(0.3f);
            x.setAltitude(10);
            x.setTime(System.currentTimeMillis());
            x.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
            m.setTestProviderLocation(p, x);
            long wait = start + (i + 1) * 1000L - SystemClock.elapsedRealtime();
            if (wait > 0) {
                Thread.sleep(wait);
            }
        }
        m.removeTestProvider(p);
        System.out.println("end");
        System.exit(0);
    }
}
