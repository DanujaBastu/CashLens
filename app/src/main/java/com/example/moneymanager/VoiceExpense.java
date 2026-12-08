package com.example.moneymanager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class VoiceExpense {
    private static final List<String> DIGIT_WORDS = Arrays.asList(
            "nol", "satu", "dua", "tiga", "empat", "lima", "enam", "tujuh", "delapan", "sembilan");
    private static final String NUMBER_WORD =
            "(?:nol|satu|dua|tiga|empat|lima|enam|tujuh|delapan|sembilan|"
                    + "sepuluh|sebelas|belas|puluh|seratus|ratus|seribu|sejuta)";
    private static final Pattern MONEY = Pattern.compile(
            "(?<![\\p{L}\\p{N}.,+\\-])(?:(seharga|sebanyak|harganya)\\s+)?(rp\\.?\\s*)?"
                    + "([0-9]{1,3}(?:\\.[0-9]{3})+|[0-9]+|"
                    + NUMBER_WORD + "(?:\\s+" + NUMBER_WORD + ")*)"
                    + "(?:\\s*(ribu|juta))?(?:\\s*(rupiah))?(?![\\p{L}\\p{N}]|[.,][0-9])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern QUANTITY_UNIT = Pattern.compile(
            "^\\s+(?:porsi|gelas|botol|bungkus|paket|buah|pasang|lembar|biji|unit|barang|pcs|orang|kali|kilo|kg)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PRICE_JOIN = Pattern.compile("\\s*(?:dan|atau|sama|plus|,)?\\s*",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NON_WORD_TAIL = Pattern.compile("[\\s\\p{Punct}]*");
    private static final Pattern INTRO = Pattern.compile(
            "^(?:(?:saya|aku|gue|gua|gw|tadi|barusan|baru|abis|habis|udah|sudah)\\b[\\s,]*)+",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE_EDGES = Pattern.compile(
            "^[\\s\\p{Punct}]+|[\\s\\p{Punct}]+$");
    private static final Pattern TITLE_CONNECTORS = Pattern.compile(
            "^(?:buat|untuk)\\s+|(?:^|\\s+)(?:dan|atau|seharga|sebanyak|harganya)$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPLICIT_EXPENSE_PREFIX = Pattern.compile(
            "^(?:(?:saya|aku|gue|gua|gw|tadi|barusan|baru|abis|habis|udah|sudah)\\b[\\s,]*)*"
                    + "(?:pengeluaran|uang\\s+keluar|dana\\s+keluar)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPLICIT_INCOME_PREFIX = Pattern.compile(
            "^(?:(?:saya|aku|gue|gua|gw|tadi|barusan|baru|abis|habis|udah|sudah)\\b[\\s,]*)*"
                    + "(?:pemasukan|pemasukkan|uang\\s+masuk|dana\\s+masuk|transfer\\s+masuk)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPENSE_KEYWORDS = Pattern.compile(
            "\\b(?:beli|membeli|bayar|membayar|beliin|bayarin|belanja|pesan|order|"
                    + "buat\\s+beli|habis\\s+buat|ongkir|parkir|sewa|tagihan|cicilan)\\b"
                    + "|(?<!uang\\s)\\bjajan\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern INCOME_KEYWORDS = Pattern.compile(
            "\\b(?:pemasukan|pemasukkan|uang\\s+masuk|dana\\s+masuk|transfer\\s+masuk|"
                    + "dapat|dapet|terima|diterima|gaji|gajian|bonus|thr|"
                    + "uang\\s+saku|uang\\s+jajan\\s+dari|kiriman|dibayar|"
                    + "jual|penjualan|profit|untung|cashback|refund|beasiswa|"
                    + "honor|komisi|dividen|freelance|hadiah|nabung|setor)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern INCOME_TITLE_PREFIX = Pattern.compile(
            "^(?:(?:pemasukan|pemasukkan|uang\\s+masuk|dana\\s+masuk|transfer\\s+masuk|"
                    + "dapat|dapet|terima|diterima)\\b[\\s,:-]*)+",
            Pattern.CASE_INSENSITIVE);
    private static final String SHOPPING_CATEGORY = "Belanja";
    private static final Map<String, Pattern> CATEGORY_WORDS = categoryWords();
    private static final Map<String, Pattern> INCOME_CATEGORY_WORDS = incomeCategoryWords();
    private static final Pattern SHOPPING = words("belanja");

    final long amount;
    final String title;
    final String category;
    final boolean income;

    private VoiceExpense(long amount, String title, String category, boolean income) {
        this.amount = amount;
        this.title = title;
        this.category = category;
        this.income = income;
    }

    static VoiceExpense parse(String transcript) {
        List<AmountMatch> marked = new ArrayList<>();
        List<AmountMatch> unmarked = new ArrayList<>();
        Matcher matcher = MONEY.matcher(transcript);
        while (matcher.find()) {
            String number = matcher.group(3).toLowerCase(Locale.ROOT);
            String scale = matcher.group(4);
            boolean hasCurrency = matcher.group(2) != null || scale != null || matcher.group(5) != null;
            if (!hasCurrency && QUANTITY_UNIT.matcher(transcript.substring(matcher.end())).lookingAt()) {
                continue;
            }
            boolean hasMarker = matcher.group(1) != null || hasCurrency
                    || number.equals("seribu") || number.equals("sejuta");
            AmountMatch candidate = new AmountMatch(matcher.start(), matcher.end(), toRupiah(number, scale));
            if (hasMarker) {
                marked.add(candidate);
            } else {
                unmarked.add(candidate);
            }
        }

        List<AmountMatch> prices = marked;
        if (marked.size() == 1) {
            AmountMatch markedPrice = marked.get(0);
            for (AmountMatch candidate : unmarked) {
                int gapStart = Math.min(markedPrice.end, candidate.end);
                int gapEnd = Math.max(markedPrice.start, candidate.start);
                if (PRICE_JOIN.matcher(transcript.substring(gapStart, gapEnd)).matches()) {
                    prices.add(candidate);
                }
            }
            prices.sort(Comparator.comparingInt(price -> price.start));
        } else if (prices.isEmpty() && !unmarked.isEmpty()) {
            AmountMatch last = unmarked.get(unmarked.size() - 1);
            if (NON_WORD_TAIL.matcher(transcript.substring(last.end)).matches()) {
                prices = unmarked;
            }
        }
        long amount = prices.size() == 1 ? prices.get(0).value : 0;
        boolean income = detectIncome(transcript);
        String title = titleWithoutPrices(transcript, prices, income);
        return new VoiceExpense(amount, title, categoryFor(title, income), income);
    }

    private static boolean detectIncome(String transcript) {
        if (transcript == null) return false;
        String clean = transcript.trim();
        if (clean.isEmpty()) return false;
        if (EXPLICIT_EXPENSE_PREFIX.matcher(clean).find()) return false;
        if (EXPLICIT_INCOME_PREFIX.matcher(clean).find()) return true;
        if (EXPENSE_KEYWORDS.matcher(clean).find()) return false;
        return INCOME_KEYWORDS.matcher(clean).find();
    }

    private static long toRupiah(String number, String scale) {
        try {
            long value = Character.isDigit(number.charAt(0))
                    ? Long.parseLong(number.replace(".", "")) : spokenNumber(number);
            long multiplier = "ribu".equalsIgnoreCase(scale) ? 1_000
                    : "juta".equalsIgnoreCase(scale) ? 1_000_000 : 1;
            return Math.multiplyExact(value, multiplier);
        } catch (NumberFormatException | ArithmeticException ignored) {
            return 0;
        }
    }

    private static long spokenNumber(String number) {
        if (number.equals("seribu")) return 1_000;
        if (number.equals("sejuta")) return 1_000_000;
        String[] words = number.split("\\s+");
        int hundreds = 0;
        int start = 0;
        if (words[0].equals("seratus")) {
            hundreds = 100;
            start = 1;
        } else if (words.length >= 2 && words[1].equals("ratus")) {
            int digit = DIGIT_WORDS.indexOf(words[0]);
            if (digit < 1) return 0;
            hundreds = digit * 100;
            start = 2;
        }
        int remaining = words.length - start;
        if (remaining == 0) return hundreds;
        if (remaining == 1) {
            String word = words[start];
            if (word.equals("sepuluh")) return hundreds + 10;
            if (word.equals("sebelas")) return hundreds + 11;
            int digit = DIGIT_WORDS.indexOf(word);
            return digit < 0 ? 0 : hundreds + digit;
        }
        int leading = DIGIT_WORDS.indexOf(words[start]);
        if (leading < 1) return 0;
        if (words[start + 1].equals("belas") && remaining == 2) return hundreds + 10 + leading;
        if (!words[start + 1].equals("puluh") || remaining > 3) return 0;
        int units = remaining == 3 ? DIGIT_WORDS.indexOf(words[start + 2]) : 0;
        return units < 0 ? 0 : hundreds + leading * 10 + units;
    }

    private static String titleWithoutPrices(String transcript, List<AmountMatch> prices, boolean income) {
        StringBuilder result = new StringBuilder();
        int cursor = 0;
        for (AmountMatch price : prices) {
            result.append(transcript, cursor, price.start).append(' ');
            cursor = price.end;
        }
        result.append(transcript.substring(cursor));
        String title = TITLE_EDGES.matcher(result).replaceAll("");
        title = INTRO.matcher(title).replaceFirst("");
        if (income) {
            String stripped = INCOME_TITLE_PREFIX.matcher(title).replaceFirst("");
            stripped = TITLE_EDGES.matcher(stripped).replaceAll("");
            if (!stripped.isEmpty()) {
                title = stripped;
            }
        }
        title = TITLE_CONNECTORS.matcher(title).replaceAll("");
        title = TITLE_EDGES.matcher(title).replaceAll("").replaceAll("\\s+", " ");
        return title.isEmpty() ? "" : Character.toUpperCase(title.charAt(0)) + title.substring(1);
    }

    private static Pattern words(String alternatives) {
        return Pattern.compile("\\b(?:" + alternatives + ")\\b", Pattern.CASE_INSENSITIVE);
    }

    private static Map<String, Pattern> categoryWords() {
        Map<String, Pattern> keywords = new HashMap<>();
        keywords.put("Makanan dan minuman",
                words("makan|minum|sarapan|makanan|minuman|ayam geprek|nasi|mie|mi|kopi|roti|restoran"));
        keywords.put("Transportasi",
                words("bensin|parkir|angkot|ojek|ojol|gojek|grab|taksi|kereta|bus|tol|transportasi|oli"));
        keywords.put(SHOPPING_CATEGORY, words("sepatu|sandal|baju|celana|pakaian|tas|sembako|sabun|perabot"));
        keywords.put("Pendidikan", words("sekolah|kuliah|spp|kursus|buku pelajaran|alat tulis|pendidikan"));
        keywords.put("Hiburan", words("bioskop|nonton|film|konser|game|gim|hiburan"));
        keywords.put("Kesehatan", words("obat|dokter|apotek|klinik|rumah sakit|vitamin|kesehatan"));
        return keywords;
    }

    private static Map<String, Pattern> incomeCategoryWords() {
        Map<String, Pattern> keywords = new HashMap<>();
        keywords.put("Gaji", words("gaji|gajian|upah|honor"));
        keywords.put("Bonus & THR", words("bonus|thr|insentif|tunjangan"));
        keywords.put("Freelance & Usaha", words("freelance|proyek|project|klien|jual|penjualan|profit|untung|usaha|komisi|omzet"));
        keywords.put("Uang Saku", words("uang\\s+saku|uang\\s+jajan|kiriman|beasiswa"));
        keywords.put("Investasi & Dividen", words("dividen|investasi|saham|reksadana|bunga|deposito|kupon"));
        keywords.put("Hadiah & Cashback", words("hadiah|cashback|refund|kado|angpao"));
        return keywords;
    }

    private static String categoryFor(String title, boolean income) {
        Map<String, Pattern> rules = income ? INCOME_CATEGORY_WORDS : CATEGORY_WORDS;
        String category = "";
        for (Map.Entry<String, Pattern> rule : rules.entrySet()) {
            if (!rule.getValue().matcher(title).find()) continue;
            if (!category.isEmpty()) return "";
            category = rule.getKey();
        }
        if (!income && category.isEmpty() && SHOPPING.matcher(title).find()) {
            return SHOPPING_CATEGORY;
        }
        return category;
    }

    private static final class AmountMatch {
        final int start;
        final int end;
        final long value;

        AmountMatch(int start, int end, long value) {
            this.start = start;
            this.end = end;
            this.value = value;
        }
    }
}
