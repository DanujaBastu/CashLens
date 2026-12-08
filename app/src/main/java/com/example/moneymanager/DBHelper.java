package com.example.moneymanager;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DBHelper extends SQLiteOpenHelper {
    public static final int WALLET_DELETE_FAILED = -1;
    public static final int WALLET_DELETE_LAST = 0;
    public static final int WALLET_DELETED = 1;
    public static final int WALLET_ARCHIVED = 2;

    private static final String DB_NAME = "money.db";
    private static final int DB_VERSION = 6;
    private static final String TABLE = "transactions";
    private static final String TABLE_WALLETS = "wallets";
    private static final String TABLE_BUDGETS = "budgets";
    private static volatile DBHelper instance;

    private final Context appContext;

    public DBHelper(Context ctx) {
        super(ctx.getApplicationContext(), DB_NAME, null, DB_VERSION);
        this.appContext = ctx.getApplicationContext();
    }

    public static DBHelper getInstance(Context ctx) {
        if (instance == null) {
            synchronized (DBHelper.class) {
                if (instance == null) {
                    instance = new DBHelper(ctx.getApplicationContext());
                }
            }
        }
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "date TEXT NOT NULL,"
                + "amount INTEGER NOT NULL,"
                + "income INTEGER NOT NULL DEFAULT 0,"
                + "category TEXT NOT NULL DEFAULT 'Lainnya',"
                + "method TEXT NOT NULL,"
                + "title TEXT NOT NULL DEFAULT '',"
                + "store TEXT NOT NULL DEFAULT '',"
                + "location TEXT NOT NULL DEFAULT '',"
                + "latitude REAL,"
                + "longitude REAL,"
                + "notes TEXT,"
                + "photo TEXT,"
                + "user_id TEXT NOT NULL DEFAULT 'guest',"
                + "wallet_id INTEGER NOT NULL DEFAULT 1,"
                + "is_transfer INTEGER NOT NULL DEFAULT 0)");
        createWalletsTable(db);
        createBudgetsTable(db);
        createIndexes(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        if (oldV < 2) {
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN income INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN category TEXT NOT NULL DEFAULT 'Lainnya'");
        }
        if (oldV < 3) {
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN title TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN store TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN location TEXT NOT NULL DEFAULT ''");
        }
        if (oldV < 4) {
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN latitude REAL");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN longitude REAL");
        }
        if (oldV < 5) {
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN user_id TEXT NOT NULL DEFAULT 'guest'");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN wallet_id INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN is_transfer INTEGER NOT NULL DEFAULT 0");
            createWalletsTable(db);
            createBudgetsTable(db);
            createIndexes(db);

            long primaryId = insertDefaultMainPocket(db, SessionManager.GUEST_USER_ID);
            if (primaryId > 0) {
                db.execSQL("UPDATE " + TABLE + " SET wallet_id=? WHERE user_id=?",
                        new Object[]{primaryId, SessionManager.GUEST_USER_ID});
            }
            migratePreferencesBudgets(db);
        }
        if (oldV < 6) {
            boolean addedIcon = addColumnIfMissing(db, TABLE_WALLETS,
                    "icon_key", "TEXT NOT NULL DEFAULT 'WALLET'");
            addColumnIfMissing(db, TABLE_WALLETS,
                    "pocket_kind", "TEXT NOT NULL DEFAULT 'SPENDING'");
            addColumnIfMissing(db, TABLE_WALLETS,
                    "target_amount", "TEXT NOT NULL DEFAULT '0'");
            addColumnIfMissing(db, TABLE_WALLETS,
                    "linked_category", "TEXT NOT NULL DEFAULT ''");
            addColumnIfMissing(db, TABLE_WALLETS,
                    "is_archived", "INTEGER NOT NULL DEFAULT 0");
            if (addedIcon) {
                db.execSQL("UPDATE " + TABLE_WALLETS + " SET icon_key='BANK' WHERE type='BANK'");
                db.execSQL("UPDATE " + TABLE_WALLETS + " SET icon_key='EWALLET' WHERE type='EWALLET'");
                db.execSQL("UPDATE " + TABLE_WALLETS + " SET icon_key='CASH' WHERE type='CASH'");
            }
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_wallets_user_active ON "
                    + TABLE_WALLETS + "(user_id, is_archived)");
        }
    }

    private boolean addColumnIfMissing(SQLiteDatabase db, String table, String column, String definition) {
        if (hasColumn(db, table, column)) return false;
        db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        return true;
    }

    private boolean hasColumn(SQLiteDatabase db, String table, String column) {
        try (Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            int nameIndex = c.getColumnIndex("name");
            while (c.moveToNext()) {
                if (nameIndex >= 0 && column.equalsIgnoreCase(c.getString(nameIndex))) {
                    return true;
                }
            }
        }
        return false;
    }

    private void createWalletsTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_WALLETS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id TEXT NOT NULL,"
                + "name TEXT NOT NULL,"
                + "type TEXT NOT NULL,"
                + "initial_balance INTEGER NOT NULL DEFAULT 0,"
                + "pocket_kind TEXT NOT NULL DEFAULT 'SPENDING',"
                + "target_amount TEXT NOT NULL DEFAULT '0',"
                + "icon_key TEXT NOT NULL DEFAULT 'WALLET',"
                + "linked_category TEXT NOT NULL DEFAULT '',"
                + "is_archived INTEGER NOT NULL DEFAULT 0)");
    }

    private void createBudgetsTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_BUDGETS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id TEXT NOT NULL,"
                + "month_key TEXT NOT NULL,"
                + "category TEXT NOT NULL DEFAULT '',"
                + "amount INTEGER NOT NULL DEFAULT 0,"
                + "UNIQUE(user_id, month_key, category) ON CONFLICT REPLACE)");
    }

    private void createIndexes(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_transactions_user_date ON "
                + TABLE + "(user_id, date DESC, id DESC)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_transactions_user_wallet ON "
                + TABLE + "(user_id, wallet_id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_wallets_user ON "
                + TABLE_WALLETS + "(user_id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_wallets_user_active ON "
                + TABLE_WALLETS + "(user_id, is_archived)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_budgets_user_month ON "
                + TABLE_BUDGETS + "(user_id, month_key)");
    }

    private long insertDefaultMainPocket(SQLiteDatabase db, String userId) {
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("name", "Kantong Utama");
        v.put("type", Wallet.TYPE_CASH);
        v.put("initial_balance", 0L);
        v.put("pocket_kind", Wallet.KIND_SPENDING);
        v.put("target_amount", "0");
        v.put("icon_key", Wallet.ICON_WALLET);
        v.put("linked_category", "");
        v.put("is_archived", 0);
        return db.insert(TABLE_WALLETS, null, v);
    }

    private void migratePreferencesBudgets(SQLiteDatabase db) {
        SharedPreferences prefs = appContext.getSharedPreferences("cash_lens", Context.MODE_PRIVATE);
        Map<String, ?> all = prefs.getAll();
        if (all == null || all.isEmpty()) return;

        String currentMonth = MainActivity.currentMonthKey();
        boolean currentMonthMigrated = false;
        long legacyMonthly = 0;

        for (Map.Entry<String, ?> entry : all.entrySet()) {
            Object raw = entry.getValue();
            if (!(raw instanceof Number)) continue;
            long amount = ((Number) raw).longValue();
            if (amount <= 0) continue;

            String key = entry.getKey();
            if ("monthly_budget".equals(key)) {
                legacyMonthly = amount;
            } else if (key.startsWith("monthly_budget_")) {
                String month = key.substring("monthly_budget_".length());
                if (month.matches("[0-9]{4}-[0-9]{2}")) {
                    upsertBudgetRow(db, SessionManager.GUEST_USER_ID, month, "", amount);
                    if (month.equals(currentMonth)) currentMonthMigrated = true;
                }
            } else if (key.startsWith("category_budget_")) {
                String rest = key.substring("category_budget_".length());
                int sep = rest.indexOf('_');
                if (sep == 7 && sep + 1 < rest.length()) {
                    String month = rest.substring(0, sep);
                    String category = rest.substring(sep + 1);
                    if (month.matches("[0-9]{4}-[0-9]{2}")) {
                        upsertBudgetRow(db, SessionManager.GUEST_USER_ID, month, category, amount);
                    }
                }
            }
        }
        if (legacyMonthly > 0 && !currentMonthMigrated) {
            upsertBudgetRow(db, SessionManager.GUEST_USER_ID, currentMonth, "", legacyMonthly);
        }
    }

    private void upsertBudgetRow(SQLiteDatabase db, String userId, String monthKey, String category, long amount) {
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("month_key", monthKey);
        v.put("category", category == null ? "" : category);
        v.put("amount", amount);
        db.insertWithOnConflict(TABLE_BUDGETS, null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private ContentValues toValues(Transaction t) {
        ContentValues v = new ContentValues();
        v.put("user_id", t.userId == null || t.userId.isEmpty() ? SessionManager.GUEST_USER_ID : t.userId);
        v.put("wallet_id", t.walletId > 0 ? t.walletId : 1);
        v.put("is_transfer", t.isTransfer ? 1 : 0);
        v.put("date", t.date);
        v.put("amount", t.amount);
        v.put("income", t.income ? 1 : 0);
        v.put("category", t.category);
        v.put("method", t.method == null ? "Cash" : t.method);
        v.put("title", t.title == null ? "" : t.title);
        v.put("store", t.store == null ? "" : t.store);
        v.put("location", t.location == null ? "" : t.location);
        if (TransactionLocation.valid(t.latitude, t.longitude)) {
            v.put("latitude", t.latitude);
            v.put("longitude", t.longitude);
        } else {
            v.putNull("latitude");
            v.putNull("longitude");
        }
        v.put("notes", t.notes);
        v.put("photo", t.photoPath);
        return v;
    }

    private ContentValues walletToValues(Wallet w) {
        String icon = Wallet.normalizeIconKey(w.iconKey, w.type);
        String kind = Wallet.KIND_SAVING.equals(w.pocketKind) ? Wallet.KIND_SAVING : Wallet.KIND_SPENDING;
        BigInteger target = Wallet.KIND_SAVING.equals(kind) && w.targetAmount != null && w.targetAmount.signum() > 0
                ? w.targetAmount : BigInteger.ZERO;
        String linked = w.linkedCategory == null ? "" : w.linkedCategory.trim();
        ContentValues v = new ContentValues();
        v.put("user_id", w.userId == null || w.userId.isEmpty() ? SessionManager.GUEST_USER_ID : w.userId);
        v.put("name", w.name == null ? "" : w.name.trim());
        v.put("type", w.type == null || w.type.isEmpty() ? Wallet.typeForIcon(icon) : w.type);
        v.put("initial_balance", w.initialBalance);
        v.put("pocket_kind", kind);
        v.put("target_amount", target.toString());
        v.put("icon_key", icon);
        v.put("linked_category", linked);
        v.put("is_archived", w.archived ? 1 : 0);
        return v;
    }

    private Transaction fromCursor(Cursor c) {
        Transaction t = new Transaction();
        t.id = c.getLong(c.getColumnIndexOrThrow("id"));
        t.userId = c.getString(c.getColumnIndexOrThrow("user_id"));
        t.walletId = c.getLong(c.getColumnIndexOrThrow("wallet_id"));
        t.isTransfer = c.getInt(c.getColumnIndexOrThrow("is_transfer")) == 1;
        t.date = c.getString(c.getColumnIndexOrThrow("date"));
        t.amount = c.getLong(c.getColumnIndexOrThrow("amount"));
        t.income = c.getInt(c.getColumnIndexOrThrow("income")) == 1;
        t.category = c.getString(c.getColumnIndexOrThrow("category"));
        t.method = c.getString(c.getColumnIndexOrThrow("method"));
        t.title = c.getString(c.getColumnIndexOrThrow("title"));
        t.store = c.getString(c.getColumnIndexOrThrow("store"));
        t.location = c.getString(c.getColumnIndexOrThrow("location"));
        int latitude = c.getColumnIndexOrThrow("latitude");
        int longitude = c.getColumnIndexOrThrow("longitude");
        if (!c.isNull(latitude) && !c.isNull(longitude)) {
            double lat = c.getDouble(latitude);
            double lon = c.getDouble(longitude);
            if (TransactionLocation.valid(lat, lon)) {
                t.latitude = lat;
                t.longitude = lon;
            }
        }
        t.notes = c.getString(c.getColumnIndexOrThrow("notes"));
        t.photoPath = c.getString(c.getColumnIndexOrThrow("photo"));
        if (t.notes == null) t.notes = "";
        return t;
    }

    private Wallet walletFromCursor(Cursor c) {
        String type = c.getString(c.getColumnIndexOrThrow("type"));
        return new Wallet(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("user_id")),
                c.getString(c.getColumnIndexOrThrow("name")),
                type,
                c.getLong(c.getColumnIndexOrThrow("initial_balance")),
                c.getString(c.getColumnIndexOrThrow("pocket_kind")),
                Wallet.parseTarget(c.getString(c.getColumnIndexOrThrow("target_amount"))),
                c.getString(c.getColumnIndexOrThrow("icon_key")),
                c.getString(c.getColumnIndexOrThrow("linked_category")),
                c.getInt(c.getColumnIndexOrThrow("is_archived")) == 1
        );
    }

    // WALLETS / POCKETS CRUD
    public List<Wallet> ensureDefaultWallets(String userId) {
        List<Wallet> wallets = getWallets(userId);
        if (!wallets.isEmpty()) return wallets;

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            wallets = getWallets(userId);
            if (wallets.isEmpty()) {
                insertDefaultMainPocket(db, userId);
                db.setTransactionSuccessful();
            }
        } finally {
            db.endTransaction();
        }
        return getWallets(userId);
    }

    /** Returns only active (non-archived) pockets for Home, Form, and Transfer. */
    public List<Wallet> getWallets(String userId) {
        List<Wallet> wallets = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(TABLE_WALLETS, null,
                "user_id=? AND is_archived=0",
                new String[]{userId}, null, null, "id ASC")) {
            while (c.moveToNext()) wallets.add(walletFromCursor(c));
        }
        return wallets;
    }

    /** Returns all pockets including archived ones (for history & export name lookup). */
    public List<Wallet> getAllWallets(String userId) {
        List<Wallet> wallets = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(TABLE_WALLETS, null,
                "user_id=?",
                new String[]{userId}, null, null, "id ASC")) {
            while (c.moveToNext()) wallets.add(walletFromCursor(c));
        }
        return wallets;
    }

    public Map<Long, String> getWalletNamesMap(String userId) {
        Map<Long, String> map = new LinkedHashMap<>();
        for (Wallet wallet : getAllWallets(userId)) {
            map.put(wallet.id, wallet.name);
        }
        return map;
    }

    /** Computes accurate BigInteger balances and returns only active pockets. */
    public List<Wallet> getWalletsWithBalances(String userId) {
        ensureDefaultWallets(userId);
        List<Wallet> allWallets = getAllWallets(userId);
        Map<Long, Wallet> byId = new LinkedHashMap<>();
        Wallet firstActive = null;
        for (Wallet wallet : allWallets) {
            wallet.balance = BigInteger.valueOf(wallet.initialBalance);
            byId.put(wallet.id, wallet);
            if (!wallet.archived && firstActive == null) {
                firstActive = wallet;
            }
        }
        try (Cursor c = getReadableDatabase().query(TABLE,
                new String[]{"wallet_id", "income", "amount"},
                "user_id=?", new String[]{userId}, null, null, null)) {
            while (c.moveToNext()) {
                long walletId = c.getLong(0);
                boolean income = c.getInt(1) == 1;
                BigInteger amount = BigInteger.valueOf(c.getLong(2));
                Wallet target = byId.get(walletId);
                if (target == null) target = firstActive;
                if (target != null) {
                    target.balance = income ? target.balance.add(amount) : target.balance.subtract(amount);
                }
            }
        }
        List<Wallet> active = new ArrayList<>();
        for (Wallet wallet : allWallets) {
            if (!wallet.archived) active.add(wallet);
        }
        return active;
    }

    public long insertWallet(Wallet wallet) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            String activeUser = wallet.userId == null || wallet.userId.isEmpty()
                    ? SessionManager.GUEST_USER_ID : wallet.userId;
            wallet.userId = activeUser;
            String linked = wallet.linkedCategory == null ? "" : wallet.linkedCategory.trim();
            if (!linked.isEmpty()) {
                clearLinkedCategory(db, activeUser, linked, -1);
            }
            long id = db.insert(TABLE_WALLETS, null, walletToValues(wallet));
            if (id != -1) {
                wallet.id = id;
                db.setTransactionSuccessful();
            }
            return id;
        } finally {
            db.endTransaction();
        }
    }

    public int updateWallet(Wallet wallet) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            String activeUser = wallet.userId == null || wallet.userId.isEmpty()
                    ? SessionManager.GUEST_USER_ID : wallet.userId;
            wallet.userId = activeUser;
            String linked = wallet.linkedCategory == null ? "" : wallet.linkedCategory.trim();
            if (!linked.isEmpty()) {
                clearLinkedCategory(db, activeUser, linked, wallet.id);
            }
            int updated = db.update(TABLE_WALLETS, walletToValues(wallet),
                    "id=? AND user_id=?",
                    new String[]{String.valueOf(wallet.id), activeUser});
            if (updated > 0) {
                db.setTransactionSuccessful();
            }
            return updated;
        } finally {
            db.endTransaction();
        }
    }

    private void clearLinkedCategory(SQLiteDatabase db, String userId, String category, long excludeWalletId) {
        ContentValues clear = new ContentValues();
        clear.put("linked_category", "");
        if (excludeWalletId > 0) {
            db.update(TABLE_WALLETS, clear,
                    "user_id=? AND linked_category=? AND id!=?",
                    new String[]{userId, category, String.valueOf(excludeWalletId)});
        } else {
            db.update(TABLE_WALLETS, clear,
                    "user_id=? AND linked_category=?",
                    new String[]{userId, category});
        }
    }

    public int archiveOrDeleteWallet(String userId, long walletId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            int activeCount = 0;
            try (Cursor c = db.rawQuery(
                    "SELECT COUNT(*) FROM " + TABLE_WALLETS + " WHERE user_id=? AND is_archived=0",
                    new String[]{userId})) {
                if (c.moveToFirst()) activeCount = c.getInt(0);
            }
            if (activeCount <= 1) {
                return WALLET_DELETE_LAST;
            }

            int txCount = 0;
            try (Cursor c = db.rawQuery(
                    "SELECT COUNT(*) FROM " + TABLE + " WHERE user_id=? AND wallet_id=?",
                    new String[]{userId, String.valueOf(walletId)})) {
                if (c.moveToFirst()) txCount = c.getInt(0);
            }

            if (txCount > 0) {
                ContentValues archive = new ContentValues();
                archive.put("is_archived", 1);
                archive.put("linked_category", "");
                int updated = db.update(TABLE_WALLETS, archive,
                        "id=? AND user_id=? AND is_archived=0",
                        new String[]{String.valueOf(walletId), userId});
                if (updated > 0) {
                    db.setTransactionSuccessful();
                    return WALLET_ARCHIVED;
                }
            } else {
                int deleted = db.delete(TABLE_WALLETS,
                        "id=? AND user_id=? AND is_archived=0",
                        new String[]{String.valueOf(walletId), userId});
                if (deleted > 0) {
                    db.setTransactionSuccessful();
                    return WALLET_DELETED;
                }
            }
            return WALLET_DELETE_FAILED;
        } finally {
            db.endTransaction();
        }
    }

    public Wallet findActiveWalletByCategory(String userId, String category) {
        if (category == null || category.trim().isEmpty()) return null;
        String normalized = Transaction.displayCategory(category.trim());
        try (Cursor c = getReadableDatabase().query(TABLE_WALLETS, null,
                "user_id=? AND is_archived=0 AND (linked_category=? OR linked_category=?)",
                new String[]{userId, normalized, category.trim()}, null, null, "id ASC", "1")) {
            return c.moveToFirst() ? walletFromCursor(c) : null;
        }
    }

    // TRANSACTIONS CRUD
    public long insert(Transaction t) {
        return getWritableDatabase().insert(TABLE, null, toValues(t));
    }

    public boolean insertTransfer(String userId, Wallet fromWallet, Wallet toWallet,
                                  long amount, String date, String notes) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Transaction outgoing = new Transaction();
            outgoing.userId = userId;
            outgoing.walletId = fromWallet.id;
            outgoing.isTransfer = true;
            outgoing.income = false;
            outgoing.date = date;
            outgoing.amount = amount;
            outgoing.category = "Transfer";
            outgoing.method = Wallet.legacyMethod(fromWallet.type);
            outgoing.title = "Transfer ke " + toWallet.name;
            outgoing.store = "";
            outgoing.location = "";
            outgoing.notes = notes == null ? "" : notes;

            Transaction incoming = new Transaction();
            incoming.userId = userId;
            incoming.walletId = toWallet.id;
            incoming.isTransfer = true;
            incoming.income = true;
            incoming.date = date;
            incoming.amount = amount;
            incoming.category = "Transfer";
            incoming.method = Wallet.legacyMethod(toWallet.type);
            incoming.title = "Transfer dari " + fromWallet.name;
            incoming.store = "";
            incoming.location = "";
            incoming.notes = notes == null ? "" : notes;

            long outId = db.insert(TABLE, null, toValues(outgoing));
            long inId = db.insert(TABLE, null, toValues(incoming));
            if (outId != -1 && inId != -1) {
                db.setTransactionSuccessful();
                return true;
            }
            return false;
        } finally {
            db.endTransaction();
        }
    }

    public List<Transaction> getAll(String userId) {
        List<Transaction> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(TABLE, null, "user_id=?",
                new String[]{userId}, null, null, "date DESC, id DESC")) {
            while (c.moveToNext()) list.add(fromCursor(c));
        }
        return list;
    }

    List<Transaction> getMappedExpenses(String userId, String month) {
        List<Transaction> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(TABLE, null,
                "user_id=? AND income=0 AND is_transfer=0 AND latitude IS NOT NULL AND longitude IS NOT NULL AND date LIKE ?",
                new String[]{userId, month + "-%"}, null, null, "date DESC, id DESC")) {
            while (c.moveToNext()) {
                Transaction transaction = fromCursor(c);
                if (transaction.latitude != null) list.add(transaction);
            }
        }
        return list;
    }

    public Transaction getById(String userId, long id) {
        try (Cursor c = getReadableDatabase().query(TABLE, null, "id=? AND user_id=?",
                new String[]{String.valueOf(id), userId}, null, null, null)) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    public int update(Transaction t) {
        String userId = t.userId == null || t.userId.isEmpty() ? SessionManager.GUEST_USER_ID : t.userId;
        return getWritableDatabase().update(TABLE, toValues(t), "id=? AND user_id=?",
                new String[]{String.valueOf(t.id), userId});
    }

    public int delete(String userId, long id) {
        return getWritableDatabase().delete(TABLE, "id=? AND user_id=?",
                new String[]{String.valueOf(id), userId});
    }

    // BUDGETS CRUD
    public long getMonthlyBudget(String userId, String monthKey) {
        return getBudgetAmount(userId, monthKey, "");
    }

    public void setMonthlyBudget(String userId, String monthKey, long amount) {
        setBudgetAmount(userId, monthKey, "", amount);
    }

    public Map<String, Long> getCategoryBudgets(String userId, String monthKey) {
        Map<String, Long> budgets = new HashMap<>();
        try (Cursor c = getReadableDatabase().query(TABLE_BUDGETS,
                new String[]{"category", "amount"},
                "user_id=? AND month_key=? AND category!=''",
                new String[]{userId, monthKey}, null, null, null)) {
            while (c.moveToNext()) {
                budgets.put(c.getString(0), c.getLong(1));
            }
        }
        return budgets;
    }

    public long getCategoryBudget(String userId, String monthKey, String category) {
        return getBudgetAmount(userId, monthKey, category);
    }

    public void setCategoryBudget(String userId, String monthKey, String category, long amount) {
        setBudgetAmount(userId, monthKey, category, amount);
    }

    private long getBudgetAmount(String userId, String monthKey, String category) {
        try (Cursor c = getReadableDatabase().query(TABLE_BUDGETS,
                new String[]{"amount"},
                "user_id=? AND month_key=? AND category=?",
                new String[]{userId, monthKey, category}, null, null, null)) {
            return c.moveToFirst() ? c.getLong(0) : 0;
        }
    }

    private void setBudgetAmount(String userId, String monthKey, String category, long amount) {
        SQLiteDatabase db = getWritableDatabase();
        if (amount <= 0) {
            db.delete(TABLE_BUDGETS, "user_id=? AND month_key=? AND category=?",
                    new String[]{userId, monthKey, category});
        } else {
            upsertBudgetRow(db, userId, monthKey, category, amount);
        }
    }
}
