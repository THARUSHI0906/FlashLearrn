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
    private static final int DB_VERSION = 1;

    static final String T_DECKS = "decks";
    static final String C_ID = "id";
    static final String C_NAME = "name";
    static final String C_CAT = "category";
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
        db.execSQL("CREATE TABLE " + T_DECKS + " ("
                + C_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + C_NAME + " TEXT NOT NULL, "
                + C_CAT + " TEXT NOT NULL, "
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
        onCreate(db);
    }

    private void seedInitialData(SQLiteDatabase db) {
        long cnId = insertDeckRaw(db, "Computer Networks", "Study", "\uD83D\uDCBB");
        long dbId = insertDeckRaw(db, "Database Systems", "Study", "\uD83D\uDDC4");
        long frId = insertDeckRaw(db, "French Vocabulary", "Languages", "\uD83C\uDDEB\uD83C\uDDF7");

        insertCardRaw(db, cnId, "What is an IP address?", "An IP address is a unique numerical label assigned to each device on a network.", 1);
        insertCardRaw(db, cnId, "What does DNS do?", "It translates domain names into IP addresses.", 1);
        insertCardRaw(db, cnId, "Which layer does TCP work at?", "The transport layer (Layer 4).", 0);

        insertCardRaw(db, dbId, "What is a primary key?", "A column or set of columns that uniquely identifies each row in a table.", 1);
        insertCardRaw(db, dbId, "What does SQL stand for?", "Structured Query Language.", 0);

        insertCardRaw(db, frId, "Bonjour", "Hello / Good morning", 1);
        insertCardRaw(db, frId, "Merci beaucoup", "Thank you very much", 0);
    }

    private long insertDeckRaw(SQLiteDatabase db, String name, String cat, String icon) {
        ContentValues cv = new ContentValues();
        cv.put(C_NAME, name);
        cv.put(C_CAT, cat);
        cv.put(C_ICON, icon);
        return db.insert(T_DECKS, null, cv);
    }

    public long addDeck(String name, String cat, String icon) {
        return insertDeckRaw(getWritableDatabase(), name, cat, icon);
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
}