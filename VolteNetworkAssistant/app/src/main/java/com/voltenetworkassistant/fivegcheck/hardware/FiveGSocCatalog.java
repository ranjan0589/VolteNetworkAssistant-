package com.voltenetworkassistant.fivegcheck.hardware;

import java.util.Locale;

/** Known 5G-capable SoC name tokens — handset may still lack NR RF. */
final class FiveGSocCatalog {

    private FiveGSocCatalog() {
    }

    static boolean isKnown5gCapableSilicon(String socModel) {
        String s = socModel.toLowerCase(Locale.US);
        if (legacyLteOnly(s)) {
            return false;
        }
        return contains(s, "snapdragon 8 gen")
                || contains(s, "snapdragon 7 gen")
                || contains(s, "snapdragon 6 gen")
                || contains(s, "snapdragon 4 gen")
                || contains(s, "snapdragon 888")
                || contains(s, "snapdragon 865")
                || contains(s, "snapdragon 855")
                || contains(s, "dimensity 9")
                || contains(s, "dimensity 8")
                || contains(s, "dimensity 7")
                || contains(s, "dimensity 6")
                || contains(s, "dimensity 5")
                || contains(s, "dimensity 4")
                || contains(s, "google tensor g")
                || contains(s, "tensor g")
                || contains(s, "exynos 2")
                || contains(s, "exynos 3")
                || contains(s, "t8300")
                || contains(s, "t8100")
                || contains(s, "sm8750")
                || contains(s, "sm8650")
                || contains(s, "sm8550")
                || contains(s, "sm8475")
                || contains(s, "sm8450")
                || contains(s, "sm8350")
                || contains(s, "sm8250");
    }

    private static boolean legacyLteOnly(String socLower) {
        return contains(socLower, "msm")
                || contains(socLower, "apq")
                || contains(socLower, "mt658")
                || contains(socLower, "mt673")
                || contains(socLower, "mt6762")
                || contains(socLower, "mt6761")
                || contains(socLower, "mt6765")
                || contains(socLower, "mt6768")
                || contains(socLower, "snapdragon 410")
                || contains(socLower, "snapdragon 425")
                || contains(socLower, "snapdragon 430")
                || contains(socLower, "snapdragon 435")
                || contains(socLower, "snapdragon 625")
                || contains(socLower, "snapdragon 630")
                || contains(socLower, "snapdragon 632")
                || contains(socLower, "snapdragon 660")
                || contains(socLower, "snapdragon 662")
                || contains(socLower, "snapdragon 665")
                || contains(socLower, "snapdragon 670")
                || contains(socLower, "snapdragon 675")
                || contains(socLower, "snapdragon 712")
                || contains(socLower, "snapdragon 720");
    }

    private static boolean contains(String haystack, String needle) {
        return !haystack.isEmpty() && haystack.contains(needle);
    }
}