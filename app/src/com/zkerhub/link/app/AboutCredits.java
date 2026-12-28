package com.zkerhub.link.app;

/** The words of the About page's Licence, Safety, Not affiliated and Credits cards, and the short data credit on the hub and the camera page. Mirrors the repository's NOTICE file (AboutCreditsTests). */
final class AboutCredits {
    static final String LICENCE_TITLE = "Licence";
    static final String LICENCE = "Zker Hub Link is licensed under the GNU General Public License version 3 only (GPL-3.0-only). It comes with no warranty (GPL-3.0 sections 15 and 16). "
            + "The source code and the full licence text (the LICENSE file) are at https://github.com/tcmean/zker-hub-link.";

    static final String SAFETY_TITLE = "Safety";
    static final String SAFETY = "The app is read-only: it never writes to the car. It is not a safety device. Speed limits and camera locations "
            + "may be wrong or missing. Obey road rules and signs; the driver alone is responsible. Use at your own risk. "
            + "Check your local law on camera alerts.";

    static final String AFFILIATION_TITLE = "Not affiliated";
    static final String AFFILIATION = "Zker Hub Link is an independent project, not affiliated with or endorsed by Zeekr, Geely or ECARX. "
            + "Zeekr and 7X are trademarks of their owners; names are used only to describe compatibility.";

    static final String CREDITS_TITLE = "Credits";

    static final String CODE = "QR code generator: Nayuki, https://github.com/nayuki/QR-Code-generator, MIT License.";
    static final String MIT_COPYRIGHT = "Copyright (c) Project Nayuki. MIT License";
    /** The MIT permission notice exactly as in the header of src/io/nayuki/qrcodegen/QrCode.java (AboutCreditsTests compares them). */
    static final String MIT_TEXT = "Permission is hereby granted, free of charge, to any person obtaining a copy of "
            + "this software and associated documentation files (the \"Software\"), to deal in "
            + "the Software without restriction, including without limitation the rights to "
            + "use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of "
            + "the Software, and to permit persons to whom the Software is furnished to do so, "
            + "subject to the following conditions:\n"
            + "- The above copyright notice and this permission notice shall be included in "
            + "all copies or substantial portions of the Software.\n"
            + "- The Software is provided \"as is\", without warranty of any kind, express or "
            + "implied, including but not limited to the warranties of merchantability, "
            + "fitness for a particular purpose and noninfringement. In no event shall the "
            + "authors or copyright holders be liable for any claim, damages or other "
            + "liability, whether in an action of contract, tort or otherwise, arising from, "
            + "out of or in connection with the Software or the use or other dealings in the "
            + "Software.";
    static final String FONT = "Sprint timer digits: Titillium Web Bold (SIL Open Font License 1.1).";
    static final String OSM = "© OpenStreetMap contributors, available under the Open Database Licence, https://www.openstreetmap.org/copyright";
    static final String DATA_BUILT = "The bundled databases (limits.bin, mapbg.bin, sg_cameras.bin covering Singapore and Peninsular Malaysia) and "
            + "downloadable regional map packs (Singapore, Malaysia and Australia, built from Geofabrik extracts at https://download.geofabrik.de/) "
            + "are under the ODbL 1.0 for OpenStreetMap parts, and the Singapore Open Data Licence 1.0 for data.gov.sg parts.";

    static final String[] SODL = {
        sodl("Location of Speed Cameras in Singapore", "22 December 2026", "Singapore Police Force"),
        sodl("Singapore Police Force Mobile Speed Cameras", "22 December 2026", "Singapore Police Force"),
        sodl("LTA School Zone", "2026", "Land Transport Authority"),
    };

    static final String FACTS_INTRO = "Facts only, no code copied: signal ids, value codes and layouts learned from these projects' published findings.";
    static final String[] FACTS = {
        "dts88/zeekr-shortcut-car, GPL-3.0, https://github.com/dts88/zeekr-shortcut-car - car signal ids and value codes, blind-spot (LCMA) signals from its pull request #174.",
        "maxim-saplin/zee-power-toys, MIT, https://github.com/maxim-saplin/zee-power-toys - charging signal ids.",
        "Dantenothing/openavm-recorder, no licence stated, https://github.com/Dantenothing/openavm-recorder - surround-camera composite layout.",
        "kitnipanz/7xdash-companion, GPL-3.0, https://github.com/kitnipanz/7xdash-companion - blind-spot (LCMA) signals on the setting_zeekr service.",
        "iheeleme/ZeePlay, GPL-3.0, https://github.com/iheeleme/ZeePlay - two navigation signal ids carry JSON bytes (its pull request #1).",
    };

    /** The eight more fact sources the findings docs credit; one string, because UI classes take no array-index numbers above 5 (AppRules). */
    static final String FACTS_MORE = "wysie/zeekr-shortcut-car, GPL-3.0, https://github.com/wysie/zeekr-shortcut-car - the Zeekr 009 camera map and notes." + "\n"
            + "FerixzTanz/CAMCORDER, GPL-3.0, https://github.com/FerixzTanz/CAMCORDER - the early HUD side-view feature and its blind-spot report." + "\n"
            + "islamamrr/Cityray-ambient, no licence stated, https://github.com/islamamrr/Cityray-ambient - Geely Cityray notes: the car_signal route, sentinel values, push rate." + "\n"
            + "jlunnn/CarPiano, MIT, https://github.com/jlunnn/CarPiano - App Lab behaviour." + "\n"
            + "lisindima/GeelyDiagnostics, no licence stated, https://github.com/lisindima/GeelyDiagnostics - the decimal id family on other Geely cars." + "\n"
            + "Evilk9088/Navi-Link, no licence stated, https://github.com/Evilk9088/Navi-Link - the description of the Amap navigation broadcast." + "\n"
            + "AndyShaman/BYDMate, PolyForm Noncommercial 1.0.0, https://github.com/AndyShaman/BYDMate - the description of the Amap navigation broadcast." + "\n"
            + "mrmees/open-android-auto, no licence stated, https://github.com/mrmees/open-android-auto - what a phone sends a car over Android Auto." + "\n"
            + "maxim-saplin/ynavi-zee, no licence stated, https://github.com/maxim-saplin/ynavi-zee - cluster and HUD projection through the Car App Library." + "\n"
            + "Michael Wilson (ZEEKR 7X Australia Facebook group) - Australian map preparation pipeline using Geofabrik extracts and osmium-tool." + "\n"
            + "Community feedback and ideas" + "\n"
            + "Members of the Zeekr 7X SG WhatsApp group" + "\n"
            + "Members of Zeekr Owners Community Malaysia (ZOCM)";

    /** The short data credit under the hub and on the camera page: OSM with its licence link, and the three data.gov.sg datasets. */
    static final String SHORT = OSM + "\n"
            + "Contains information from Location of Speed Cameras in Singapore, Singapore Police Force Mobile Speed Cameras and LTA School Zone, "
            + "from data.gov.sg, made available under the terms of the Singapore Open Data Licence version 1.0 https://data.gov.sg/open-data-licence.";

    private AboutCredits() {
    }

    /** The data.gov.sg notice the licence asks for (NOTICE carries the same words). */
    static String sodl(String dataset, String accessed, String agency) {
        return "Contains information from " + dataset + " accessed on " + accessed + " from data.gov.sg (" + agency
                + "), made available under the terms of the Singapore Open Data Licence version 1.0 https://data.gov.sg/open-data-licence.";
    }

    /** Every credits line of the About card, one string, in the order shown. */
    static String all() {
        StringBuilder b = new StringBuilder();
        b.append(CODE).append("\n").append(MIT_COPYRIGHT).append("\n").append(MIT_TEXT).append("\n").append(FONT).append("\n").append(OSM).append("\n").append(DATA_BUILT);
        for (String s : SODL) {
            b.append("\n").append(s);
        }
        b.append("\n").append(FACTS_INTRO);
        for (String s : FACTS) {
            b.append("\n").append(s);
        }
        b.append("\n").append(FACTS_MORE);
        return b.toString();
    }
}
