package com.madrassa.donation.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Convertit un montant monetaire (EUR, USD, MAD) en toutes lettres en francais
 * pour la mention legale "Arrete le present recu a la somme de ...".
 */
public final class FrenchAmountInWords {

    private static final String[] UNITS = {
            "zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf",
            "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize",
            "dix-sept", "dix-huit", "dix-neuf"
    };

    private static final String[] TENS = {
            "", "", "vingt", "trente", "quarante", "cinquante", "soixante"
    };

    private FrenchAmountInWords() {
    }

    public static String format(BigDecimal amount, String currencyCode) {
        if (amount == null) {
            return "Zéro";
        }
        BigDecimal scaled = amount.abs().setScale(2, RoundingMode.HALF_UP);
        long major = scaled.longValue();
        int minor = scaled.remainder(BigDecimal.ONE).movePointRight(2).intValue();

        String code = currencyCode == null ? "EUR" : currencyCode.trim().toUpperCase();
        String majorLabel = majorUnit(code, major);
        String minorLabel = minorUnit(code, minor);

        StringBuilder sb = new StringBuilder();
        sb.append(numberToFrench(major)).append(' ').append(majorLabel);
        if (minor > 0) {
            sb.append(" et ").append(numberToFrench(minor)).append(' ').append(minorLabel);
        }
        String text = sb.toString().trim();
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String majorUnit(String code, long n) {
        boolean plural = n > 1;
        return switch (code) {
            case "USD" -> plural ? "dollars américains" : "dollar américain";
            case "MAD" -> plural ? "dirhams marocains" : "dirham marocain";
            case "EUR" -> plural ? "euros" : "euro";
            default -> code;
        };
    }

    private static String minorUnit(String code, int n) {
        boolean plural = n > 1;
        return switch (code) {
            case "USD" -> plural ? "cents" : "cent";
            default -> plural ? "centimes" : "centime";
        };
    }

    static String numberToFrench(long n) {
        if (n == 0) {
            return "zéro";
        }
        if (n < 0) {
            return "moins " + numberToFrench(-n);
        }
        StringBuilder sb = new StringBuilder();
        long millions = n / 1_000_000;
        long remAfterMillions = n % 1_000_000;
        long thousands = remAfterMillions / 1_000;
        int rest = (int) (remAfterMillions % 1_000);

        if (millions > 0) {
            sb.append(belowThousand((int) millions)).append(millions > 1 ? " millions" : " million");
        }
        if (thousands > 0) {
            if (!sb.isEmpty()) sb.append(' ');
            if (thousands == 1) {
                sb.append("mille");
            } else {
                // "quatre-vingt" et "cent" ne prennent pas de 's' devant "mille"
                String th = belowThousand((int) thousands);
                if (th.endsWith("quatre-vingts")) {
                    th = th.substring(0, th.length() - 1);
                } else if (th.endsWith("cents")) {
                    th = th.substring(0, th.length() - 1);
                }
                sb.append(th).append(" mille");
            }
        }
        if (rest > 0) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(belowThousand(rest));
        }
        return sb.toString();
    }

    private static String belowThousand(int n) {
        if (n < 100) {
            return belowHundred(n);
        }
        int hundreds = n / 100;
        int rem = n % 100;
        String prefix = hundreds == 1 ? "cent" : UNITS[hundreds] + " cent";
        if (rem == 0) {
            return hundreds > 1 ? prefix + "s" : prefix;
        }
        return prefix + " " + belowHundred(rem);
    }

    private static String belowHundred(int n) {
        if (n < 20) {
            return UNITS[n];
        }
        if (n < 70) {
            int ten = n / 10;
            int unit = n % 10;
            if (unit == 0) return TENS[ten];
            if (unit == 1) return TENS[ten] + " et un";
            return TENS[ten] + "-" + UNITS[unit];
        }
        if (n < 80) {
            if (n == 71) return "soixante et onze";
            return "soixante-" + UNITS[n - 60];
        }
        if (n == 80) {
            return "quatre-vingts";
        }
        return "quatre-vingt-" + UNITS[n - 80];
    }
}
