package com.flashlearn.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class FlashLearnDbHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "flashlearn.db";
    private static final int DB_VERSION = 2;

    static final String T_USERS = "users";
    static final String C_UID = "id";
    static final String C_UNAME = "username";
    static final String C_PASS = "password";

    static final String T_DECKS = "decks";
    static final String C_ID = "id";
    static final String C_NAME = "name";
    static final String C_CAT = "category";
    static final String C_COLOR = "color";
    static final String C_ICON = "icon";

    static final String T_CARDS = "flashcards";
    static final String C_DECK_ID = "deck_id";
    static final String C_Q = "question";
    static final String C_A = "answer";
    static final String C_KNOWN = "is_known";

    public FlashLearnDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_USERS + " ("
                + C_UID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + C_UNAME + " TEXT UNIQUE NOT NULL, "
                + C_PASS + " TEXT NOT NULL)");

        db.execSQL("CREATE TABLE " + T_DECKS + " ("
                + C_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + C_NAME + " TEXT NOT NULL, "
                + C_CAT + " TEXT NOT NULL, "
                + C_COLOR + " INTEGER NOT NULL, "
                + C_ICON + " TEXT NOT NULL)");

        db.execSQL("CREATE TABLE " + T_CARDS + " ("
                + C_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + C_DECK_ID + " INTEGER NOT NULL, "
                + C_Q + " TEXT NOT NULL, "
                + C_A + " TEXT NOT NULL, "
                + C_KNOWN + " INTEGER DEFAULT 0)");

        seedInitialData(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + T_CARDS);
        db.execSQL("DROP TABLE IF EXISTS " + T_DECKS);
        db.execSQL("DROP TABLE IF EXISTS " + T_USERS);
        onCreate(db);
    }

    private void seedInitialData(SQLiteDatabase db) {
        ContentValues u = new ContentValues();
        u.put(C_UNAME, "student");
        u.put(C_PASS, "1234");
        db.insert(T_USERS, null, u);

        long cnId = insertDeckRaw(db, "Computer Networks", "Study", 0xFF3B9BF0, "\uD83D\uDCBB");
        long dbId = insertDeckRaw(db, "Database Systems", "Study", 0xFFA070E8, "\uD83D\uDDC4");
        long frId = insertDeckRaw(db, "French Vocabulary", "Languages", 0xFFEF6FA8, "\uD83C\uDDEB\uD83C\uDDF7");

        insertCardRaw(db, cnId, "What is an IP address?", "Unique numerical label assigned to each network device", 1);
        insertCardRaw(db, cnId, "What does DNS do?", "Translates domain names into IP addresses", 1);
        insertCardRaw(db, cnId, "Which layer does TCP work at?", "Transport layer (Layer 4)", 0);

        insertCardRaw(db, dbId, "What is a primary key?", "Column(s) that uniquely identify each table row", 1);
        insertCardRaw(db, dbId, "What does SQL stand for?", "Structured Query Language", 0);

        insertCardRaw(db, frId, "Bonjour", "Hello / Good morning", 1);
        insertCardRaw(db, frId, "Merci beaucoup", "Thank you very much", 0);
    }

    public boolean registerUser(String username, String password) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(C_UNAME, username);
        cv.put(C_PASS, password);
        long res = db.insert(T_USERS, null, cv);
        return res != -1;
    }

    public boolean loginUser(String username, String password) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(T_USERS, new String[]{C_UID},
                C_UNAME + "=? AND " + C_PASS + "=?",
                new String[]{username, password}, null, null, null);
        boolean ok = c.moveToFirst();
        c.close();
        return ok;
    }

    private long insertDeckRaw(SQLiteDatabase db, String name, String cat, int color, String icon) {
        ContentValues cv = new ContentValues();
        cv.put(C_NAME, name);
        cv.put(C_CAT, cat);
        cv.put(C_COLOR, color);
        cv.put(C_ICON, icon);
        return db.insert(T_DECKS, null, cv);
    }

    public long addDeck(String name, String cat, int color, String icon) {
        return insertDeckRaw(getWritableDatabase(), name, cat, color, icon);
    }

    private void insertCardRaw(SQLiteDatabase db, long deckId, String q, String a, int known) {
        ContentValues cv = new ContentValues();
        cv.put(C_DECK_ID, deckId);
        cv.put(C_Q, q);
        cv.put(C_A, a);
        cv.put(C_KNOWN, known);
        db.insert(T_CARDS, null, cv);
    }

    public long addCard(int deckId, String q, String a) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(C_DECK_ID, deckId);
        cv.put(C_Q, q);
        cv.put(C_A, a);
        cv.put(C_KNOWN, 0);
        return db.insert(T_CARDS, null, cv);
    }

    public void updateCardKnown(int cardId, boolean known) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(C_KNOWN, known ? 1 : 0);
        db.update(T_CARDS, cv, C_ID + "=?", new String[]{String.valueOf(cardId)});
    }

    public List<Deck> getDecks(String categoryFilter) {
        List<Deck> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c;
        if (categoryFilter == null || categoryFilter.equals("All")) {
            c = db.query(T_DECKS, null, null, null, null, null, C_ID + " ASC");
        } else {
            c = db.query(T_DECKS, null, C_CAT + "=?", new String[]{categoryFilter}, null, null, C_ID + " ASC");
        }
        if (c.moveToFirst()) {
            do {
                list.add(new Deck(
                        c.getInt(c.getColumnIndexOrThrow(C_ID)),
                        c.getString(c.getColumnIndexOrThrow(C_NAME)),
                        c.getString(c.getColumnIndexOrThrow(C_CAT)),
                        c.getInt(c.getColumnIndexOrThrow(C_COLOR)),
                        c.getString(c.getColumnIndexOrThrow(C_ICON))
                ));
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    public int getCardCountForDeck(int deckId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + T_CARDS + " WHERE " + C_DECK_ID + "=?",
                new String[]{String.valueOf(deckId)});
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        return count;
    }

    public int getTotalCardsCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + T_CARDS, null);
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        return count;
    }

    public int getKnownCardsCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + T_CARDS + " WHERE " + C_KNOWN + "=1", null);
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        return count;
    }

    public List<Flashcard> getCardsForDeck(int deckId) {
        List<Flashcard> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(T_CARDS, null, C_DECK_ID + "=?", new String[]{String.valueOf(deckId)},
                null, null, C_ID + " ASC");
        if (c.moveToFirst()) {
            do {
                list.add(new Flashcard(
                        c.getInt(c.getColumnIndexOrThrow(C_ID)),
                        c.getInt(c.getColumnIndexOrThrow(C_DECK_ID)),
                        c.getString(c.getColumnIndexOrThrow(C_Q)),
                        c.getString(c.getColumnIndexOrThrow(C_A)),
                        c.getInt(c.getColumnIndexOrThrow(C_KNOWN)) == 1
                ));
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    public List<Flashcard> getAllCards() {
        List<Flashcard> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(T_CARDS, null, null, null, null, null, C_ID + " ASC");
        if (c.moveToFirst()) {
            do {
                list.add(new Flashcard(
                        c.getInt(c.getColumnIndexOrThrow(C_ID)),
                        c.getInt(c.getColumnIndexOrThrow(C_DECK_ID)),
                        c.getString(c.getColumnIndexOrThrow(C_Q)),
                        c.getString(c.getColumnIndexOrThrow(C_A)),
                        c.getInt(c.getColumnIndexOrThrow(C_KNOWN)) == 1
                ));
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }
}