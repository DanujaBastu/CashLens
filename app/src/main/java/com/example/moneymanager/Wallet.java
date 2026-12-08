package com.example.moneymanager;

import java.math.BigInteger;

public class Wallet {
    public static final String TYPE_CASH = "CASH";
    public static final String TYPE_BANK = "BANK";
    public static final String TYPE_EWALLET = "EWALLET";

    public static final String KIND_SPENDING = "SPENDING";
    public static final String KIND_SAVING = "SAVING";

    public static final String ICON_WALLET = "WALLET";
    public static final String ICON_CASH = "CASH";
    public static final String ICON_BANK = "BANK";
    public static final String ICON_EWALLET = "EWALLET";
    public static final String ICON_SAVING = "SAVING";
    public static final String ICON_WEDDING = "WEDDING";
    public static final String ICON_FOOD = "FOOD";
    public static final String ICON_TRANSPORT = "TRANSPORT";
    public static final String ICON_EDUCATION = "EDUCATION";
    public static final String ICON_HEALTH = "HEALTH";
    public static final String ICON_TRAVEL = "TRAVEL";

    public static final String[] ALL_ICONS = {
            ICON_WALLET, ICON_CASH, ICON_BANK, ICON_EWALLET,
            ICON_SAVING, ICON_WEDDING, ICON_FOOD, ICON_TRANSPORT,
            ICON_EDUCATION, ICON_HEALTH, ICON_TRAVEL
    };

    private static final BigInteger HUNDRED = BigInteger.valueOf(100);

    public long id;
    public String userId;
    public String name;
    public String type = TYPE_CASH;
    public long initialBalance;
    public BigInteger balance = BigInteger.ZERO;
    public String pocketKind = KIND_SPENDING;
    public BigInteger targetAmount = BigInteger.ZERO;
    public String iconKey = ICON_WALLET;
    public String linkedCategory = "";
    public boolean archived;

    public Wallet() {}

    public Wallet(long id, String userId, String name, String type, long initialBalance) {
        this(id, userId, name, type, initialBalance, KIND_SPENDING, BigInteger.ZERO,
                defaultIconForType(type), "", false);
    }

    public Wallet(long id, String userId, String name, String type, long initialBalance,
                  String pocketKind, BigInteger targetAmount, String iconKey,
                  String linkedCategory, boolean archived) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.type = type == null || type.isEmpty() ? TYPE_CASH : type;
        this.initialBalance = initialBalance;
        this.balance = BigInteger.valueOf(initialBalance);
        this.pocketKind = KIND_SAVING.equals(pocketKind) ? KIND_SAVING : KIND_SPENDING;
        this.targetAmount = targetAmount == null ? BigInteger.ZERO : targetAmount.max(BigInteger.ZERO);
        this.iconKey = normalizeIconKey(iconKey, this.type);
        this.linkedCategory = linkedCategory == null ? "" : linkedCategory.trim();
        this.archived = archived;
    }

    public boolean isSaving() {
        return KIND_SAVING.equals(pocketKind);
    }

    public boolean hasTarget() {
        return isSaving() && targetAmount != null && targetAmount.signum() > 0;
    }

    public boolean hasLinkedCategory() {
        return linkedCategory != null && !linkedCategory.trim().isEmpty();
    }

    public int getProgressPercent() {
        if (!hasTarget() || balance == null || balance.signum() <= 0) {
            return 0;
        }
        BigInteger pct = balance.multiply(HUNDRED).divide(targetAmount);
        if (pct.compareTo(HUNDRED) >= 0) return 100;
        return Math.max(0, pct.intValue());
    }

    public String shortLinkedCategory() {
        if (!hasLinkedCategory()) return "";
        String display = Transaction.displayCategory(linkedCategory);
        if ("Makanan dan minuman".equals(display)) return "Makanan";
        return display;
    }

    static BigInteger parseTarget(String raw) {
        if (raw == null || raw.trim().isEmpty()) return BigInteger.ZERO;
        try {
            BigInteger value = new BigInteger(raw.trim());
            return value.signum() > 0 ? value : BigInteger.ZERO;
        } catch (NumberFormatException ignored) {
            return BigInteger.ZERO;
        }
    }

    static String defaultIconForType(String type) {
        if (TYPE_BANK.equals(type)) return ICON_BANK;
        if (TYPE_EWALLET.equals(type)) return ICON_EWALLET;
        if (TYPE_CASH.equals(type)) return ICON_CASH;
        return ICON_WALLET;
    }

    static String normalizeIconKey(String key, String fallbackType) {
        if (key != null && !key.trim().isEmpty()) {
            String upper = key.trim().toUpperCase(java.util.Locale.ROOT);
            for (String candidate : ALL_ICONS) {
                if (candidate.equals(upper)) return candidate;
            }
        }
        return defaultIconForType(fallbackType);
    }

    static String typeForIcon(String iconKey) {
        if (ICON_BANK.equals(iconKey)) return TYPE_BANK;
        if (ICON_EWALLET.equals(iconKey)) return TYPE_EWALLET;
        return TYPE_CASH;
    }

    static String iconLabel(String iconKey) {
        if (iconKey == null) return "Dompet";
        switch (iconKey) {
            case ICON_CASH: return "Tunai";
            case ICON_BANK: return "Bank";
            case ICON_EWALLET: return "E-Wallet";
            case ICON_SAVING: return "Tabungan";
            case ICON_WEDDING: return "Pernikahan";
            case ICON_FOOD: return "Makanan";
            case ICON_TRANSPORT: return "Transportasi";
            case ICON_EDUCATION: return "Pendidikan";
            case ICON_HEALTH: return "Kesehatan";
            case ICON_TRAVEL: return "Liburan";
            default: return "Dompet";
        }
    }

    static String legacyMethod(String type) {
        return TYPE_CASH.equals(type) ? "Cash" : "Card";
    }
}
