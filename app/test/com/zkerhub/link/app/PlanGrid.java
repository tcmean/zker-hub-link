package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * The case grid behind the stored plans of the meters at f52c129 (power-bar D12b): every meter look, every Show, two colour pairs, day and night, labels on and off,
 * no glow and glow while rising, over 43 shares in 0.05 steps. One line per case, the hash of the plans of all the shares. Uses only what f52c129 also has, so the same class made the stored file
 * from that commit's classes and checks the current ones.
 */
final class PlanGrid {
    /** Every 0.05 of the acceleration share alone, 0 to 1, then the regeneration shares and both together. */
    private static final double[][] SHARES = shares();
    private static final int[][] COLOURS = {{0, 1}, {4, 2}};

    private PlanGrid() {
    }

    private static double[][] shares() {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i <= 20; i++) {
            out.add(new double[] {i / 20.0, 0});
        }
        for (int i = 1; i <= 20; i++) {
            out.add(new double[] {0, i / 20.0});
        }
        out.add(new double[] {1, 1});
        out.add(new double[] {0.35, 0.35});
        return out.toArray(new double[0][]);
    }

    static List<String> lines() {
        List<String> out = new ArrayList<>();
        for (int id = 0; id < Theme.POWER_LOOK_KINDS.length; id++) {
            if (Theme.POWER_LOOK_KINDS[id] != 1) {
                continue;
            }
            for (int show = PowerBar.SHOW_BOTH; show <= PowerBar.SHOW_REGEN; show++) {
                for (int pair = 0; pair < COLOURS.length; pair++) {
                    for (int night = 0; night < 2; night++) {
                        for (int labels = 0; labels < 2; labels++) {
                            for (int glow = 0; glow < 2; glow++) {
                                Map<String, Object> m = new HashMap<>();
                                m.put(SettingsCodec.POWER_HUD_LOOK, id);
                                m.put(SettingsCodec.POWER_SHOW, show);
                                m.put(SettingsCodec.POWER_ACCEL_COLOUR, COLOURS[pair][0]);
                                m.put(SettingsCodec.POWER_REGEN_COLOUR, COLOURS[pair][1]);
                                m.put(SettingsCodec.POWER_METER_LABELS, labels == 1);
                                m.put(SettingsCodec.POWER_RISE_GLOW, glow == 1);
                                m.put(SettingsCodec.POWER_COLOUR_MODE, 0);
                                PowerBar.Look look = PowerBar.look(m);
                                CRC32 crc = new CRC32();
                                for (double[] s : SHARES) {
                                    StringBuilder b = new StringBuilder();
                                    for (PowerMeter.Op o : PowerMeter.plan(look, 480, 336, night == 1, s[0], s[1], 0, 1f, glow)) {
                                        b.append(o.kind).append(',').append(o.colour).append(',').append(o.x).append(',').append(o.y).append(',').append(o.a).append(',').append(o.b).append(',')
                                                .append(o.c).append(',').append(o.d).append(',').append(o.stroke).append(',').append(o.round).append(',').append(o.text).append(',').append(o.align).append(';');
                                    }
                                    crc.update(b.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                                }
                                out.add("id" + id + " show" + show + " pair" + pair + " night" + night + " labels" + labels + " glow" + glow + " " + Long.toHexString(crc.getValue()));
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Writes the lines to the file named by the first argument (the stored plans are made from f52c129's classes with this). */
    public static void main(String[] args) throws Exception {
        java.nio.file.Files.write(java.nio.file.Paths.get(args[0]), lines());
    }
}
