package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** The About page credits match the repository's NOTICE file and are wired in (release brief 02, items b and e). */
public final class AboutCreditsTests {
    /** Every source NOTICE names: code, font, licences, the three datasets and the six fact sources. */
    private static final String[] SOURCES = {
        "Nayuki", "nayuki/QR-Code-generator", "Titillium Web", "SIL Open Font License 1.1",
        "OpenStreetMap contributors", "https://www.openstreetmap.org/copyright", "Open Database Licence", "Peninsular Malaysia",
        "Location of Speed Cameras in Singapore", "Singapore Police Force Mobile Speed Cameras", "LTA School Zone",
        "Singapore Open Data Licence version 1.0", "https://data.gov.sg/open-data-licence",
        "dts88/zeekr-shortcut-car", "maxim-saplin/zee-power-toys", "Dantenothing/openavm-recorder",
        "kitnipanz/7xdash-companion", "iheeleme/ZeePlay",
        "https://github.com/dts88/zeekr-shortcut-car", "https://github.com/maxim-saplin/zee-power-toys",
        "https://github.com/Dantenothing/openavm-recorder", "https://github.com/kitnipanz/7xdash-companion",
        "https://github.com/iheeleme/ZeePlay",
        "https://download.geofabrik.de/", "Michael Wilson (ZEEKR 7X Australia Facebook group)",
        "Members of the Zeekr 7X SG WhatsApp group", "Members of Zeekr Owners Community Malaysia (ZOCM)",
    };

    private AboutCreditsTests() {
    }

    public static void main(String[] args) throws Exception {
        runAll(Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize());
    }

    public static void runAll(Path probeDir) throws Exception {
        String notice = read(probeDir.resolve("../NOTICE"));
        String about = AboutCredits.all();
        for (String source : SOURCES) {
            check(notice.contains(source), "NOTICE names " + source);
            check(about.contains(source), "the About credits name " + source);
        }
        // Every github.com project the findings credits table names is in NOTICE and on the About page
        String findings = read(probeDir.resolve("../docs/findings/README.md"));
        String table = findings.substring(findings.indexOf("## Credits"));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("https://github\\.com/([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)").matcher(table);
        int projects = 0;
        while (m.find()) {
            projects++;
            check(notice.contains(m.group(0)), "NOTICE credits the findings project " + m.group(1));
            check(about.contains(m.group(0)), "the About credits name the findings project " + m.group(1));
        }
        check(projects >= 13, "the findings credits table lists at least 13 github.com projects, found " + projects);
        // The full data.gov.sg lines are the same words in NOTICE and in the app
        for (String line : AboutCredits.SODL) {
            check(notice.replace("\n  ", " ").contains(line), "NOTICE has the data.gov.sg line: " + line);
        }
        check(notice.contains(AboutCredits.OSM.substring(2)), "NOTICE has the OSM line");
        check(about.contains("Copyright (c) Project Nayuki. MIT License"), "the About credits carry the Nayuki copyright line");
        check(about.contains("Permission is hereby granted, free of charge"), "the About credits carry the MIT permission text");
        String header = read(probeDir.resolve("src/io/nayuki/qrcodegen/QrCode.java")).substring(0, 1500).replaceAll("(?m)^ ?\\*? ?", "").replaceAll("\\s+", " ");
        String mit = header.substring(header.indexOf("Permission is hereby"), header.lastIndexOf("Software.") + "Software.".length());
        check(about.replaceAll("\\s+", " ").contains(mit), "the About MIT text is the QrCode.java header text");
        String stub = probeDir.resolve("NOTICE").toFile().exists() ? read(probeDir.resolve("NOTICE")) : "";
        check(stub.length() < 200 && (stub.isEmpty() || stub.contains("../NOTICE")), "app/NOTICE is absent or only points to the root NOTICE");
        check(AboutCredits.LICENCE.contains("GPL-3.0-only") && AboutCredits.LICENCE.contains("https://github.com/tcmean/zker-hub-link") && AboutCredits.LICENCE.contains("no warranty"), "Licence card");
        check(AboutCredits.SAFETY.contains("read-only") && AboutCredits.SAFETY.contains("not a safety device")
                && AboutCredits.SAFETY.contains("alone is responsible") && AboutCredits.SAFETY.contains("local law"), "Safety card");
        check(AboutCredits.AFFILIATION.contains("not affiliated with or endorsed by Zeekr, Geely or ECARX"), "Not affiliated card");
        check(AboutCredits.SHORT.contains("https://www.openstreetmap.org/copyright") && AboutCredits.SHORT.contains("LTA School Zone")
                && AboutCredits.SHORT.contains("Location of Speed Cameras in Singapore")
                && AboutCredits.SHORT.contains("Singapore Police Force Mobile Speed Cameras"), "the short credit names OSM and the datasets");
        String settings = read(probeDir.resolve("src/com/zkerhub/link/app/SettingsActivity.java"));
        for (String card : new String[] {"LICENCE", "SAFETY", "AFFILIATION"}) {
            check(settings.contains("AboutCredits." + card + ")"), "About shows the " + card + " card");
        }
        check(settings.contains("AboutCredits.all()"), "About shows the credits");
        check(read(probeDir.resolve("src/com/zkerhub/link/app/SpeedLimitActivity.java")).contains("AboutCredits.SHORT"), "hub short credit");
        check(read(probeDir.resolve("src/com/zkerhub/link/app/CameraPage.java")).contains("AboutCredits.SHORT"), "camera page short credit");
        System.out.println("ok   about credits: " + SOURCES.length + " sources in NOTICE and on the About page");
    }

    private static String read(Path p) throws java.io.IOException {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
