package com.flashlearn.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    static final int PU = 0xFF7A4BD8, DARK = 0xFF1E1B4B, BG = 0xFFF1ECFF,
            GREEN = 0xFF2E9E5B, RED = 0xFFE5483F, WHITE = 0xFFFFFFFF;

    static final String[] CATEGORIES = {"All", "Study", "Languages", "Others"};
    static final String[] NEW_DECK_CATS = {"Study", "Languages", "Others"};
    static final String[] DECK_ICONS = {"\uD83D\uDCDA", "\uD83D\uDCBB", "\uD83D\uDDC4", "\uD83C\uDDEB\uD83C\uDDF7", "\uD83C\uDFAF"};

    FlashLearnDbHelper db;
    FrameLayout content;
    LinearLayout nav;
    int tab = 0, filter = 0;
    Handler handler = new Handler(Looper.getMainLooper());

    List<Flashcard> studyCards = new ArrayList<>();
    int si, knownCount;
    boolean back, flipping;
    TextView sIcon, sLabel, sText, sHint, sCount;
    LinearLayout face;
    ProgressBar sBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = new FlashLearnDbHelper(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        nav = new LinearLayout(this);
        nav.setBackgroundColor(WHITE);
        nav.setElevation(dp(6));
        String[] names = {"Home", "Decks", "Progress"};
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            TextView t = tv(names[i], 13, DARK, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(14), 0, dp(14));
            t.setOnClickListener(v -> goTab(k));
            nav.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(nav);

        setupBackPress();
        setContentView(root);
        showSplash();
    }

    private void setupBackPress() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (tab != 0) {
                    goTab(0);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (db != null) db.close();
        super.onDestroy();
    }

    // ---------- Helpers ----------
    int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    GradientDrawable shape(int c, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c);
        g.setCornerRadius(dp(r));
        return g;
    }

    TextView tv(String t, int sp, int c, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(c);
        if (bold) v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    LinearLayout.LayoutParams lp(int w, int h, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top);
        return p;
    }

    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(shape(WHITE, 18));
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        c.setElevation(dp(3));
        return c;
    }

    Button btn(String t, int bg, int fg, boolean outline, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(fg);
        GradientDrawable g = shape(bg, 16);
        if (outline) g.setStroke(dp(2), PU);
        b.setBackground(g);
        b.setOnClickListener(l);
        return b;
    }

    LinearLayout page() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(20), dp(20), dp(20), dp(20));
        return c;
    }

    void show(View v, int t) {
        ScrollView sv = new ScrollView(this);
        sv.addView(v);
        content.removeAllViews();
        content.addView(sv);
        tab = t;
        nav.setVisibility(t < 0 ? View.GONE : View.VISIBLE);
        for (int i = 0; i < nav.getChildCount(); i++) {
            ((TextView) nav.getChildAt(i)).setTextColor(i == t ? PU : DARK);
        }
    }

    void goTab(int i) {
        if (i == 0) showHome();
        else if (i == 1) showDecks();
        else {
            int total = db.getTotalCardsCount();
            int known = db.getKnownCardsCount();
            showResults(known, Math.max(0, total - known), 2);
        }
    }

    class Ring extends View {
        int p, c;
        Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);

        Ring(Context x, int p, int c) {
            super(x);
            this.p = Math.max(0, Math.min(100, p));
            this.c = c;
            pt.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), s = w / 10f;
            RectF r = new RectF(s, s, w - s, w - s);
            pt.setStyle(Paint.Style.STROKE);
            pt.setStrokeWidth(s);
            pt.setColor((c & 0x00FFFFFF) | 0x33000000);
            cv.drawArc(r, 0, 360, false, pt);
            pt.setColor(c);
            cv.drawArc(r, -90, p * 3.6f, false, pt);
            pt.setStyle(Paint.Style.FILL);
            pt.setTextAlign(Paint.Align.CENTER);
            pt.setTextSize(w / 4f);
            pt.setTypeface(Typeface.DEFAULT_BOLD);
            pt.setColor(DARK);
            cv.drawText(p + "%", w / 2f, w / 2f + w / 12f, pt);
        }
    }

    LinearLayout topBar(String title, String right) {
        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(PU);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(14), dp(16), dp(14));
        TextView backBtn = tv("\u2190", 22, WHITE, true);
        backBtn.setPadding(0, 0, dp(12), 0);
        backBtn.setOnClickListener(v -> goTab(0));
        bar.addView(backBtn);
        TextView t = tv(title, 18, WHITE, true);
        t.setGravity(Gravity.CENTER);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView r = tv(right, 14, WHITE, true);
        bar.addView(r);
        sCount = r;
        return bar;
    }

    // ---------- 1. SPLASH ----------
    void showSplash() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setGravity(Gravity.CENTER);
        p.setMinimumHeight(getResources().getDisplayMetrics().heightPixels);
        p.addView(tv("\uD83D\uDCD6", 72, PU, false));
        p.addView(tv("FlashLearn", 36, DARK, true), lp(-2, -2, 8));
        p.addView(new ProgressBar(this), lp(-2, -2, 32));
        show(p, -1);
        handler.postDelayed(() -> {
            if (tab == -1) goTab(0);
        }, 1500);
    }

    // ---------- 2. HOME ----------
    void showHome() {
        List<Deck> allDecks = db.getDecks("All");
        int totalCards = db.getTotalCardsCount();
        int knownCards = db.getKnownCardsCount();
        int pct = totalCards == 0 ? 0 : Math.round(knownCards * 100f / totalCards);

        LinearLayout p = page();
        p.addView(tv("Hello, Learner!", 24, DARK, true));

        LinearLayout pc = card();
        pc.setOrientation(LinearLayout.HORIZONTAL);
        pc.setGravity(Gravity.CENTER_VERTICAL);
        pc.addView(new Ring(this, pct, GREEN), new LinearLayout.LayoutParams(dp(84), dp(84)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(16), 0, 0, 0);
        t.addView(tv("Your Progress", 18, DARK, true));
        t.addView(tv(knownCards + " of " + totalCards + " cards mastered", 14, DARK, false));
        pc.addView(t);
        p.addView(pc, lp(-1, -2, 16));

        LinearLayout stats = new LinearLayout(this);
        stats.addView(stat(String.valueOf(allDecks.size()), "Decks"), new LinearLayout.LayoutParams(0, -2, 1f));
        stats.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        stats.addView(stat(String.valueOf(totalCards), "Cards"), new LinearLayout.LayoutParams(0, -2, 1f));
        p.addView(stats, lp(-1, -2, 12));

        LinearLayout hdr = new LinearLayout(this);
        hdr.addView(tv("My Decks", 18, DARK, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView all = tv("See all \u2192", 14, PU, true);
        all.setOnClickListener(v -> goTab(1));
        hdr.addView(all);
        p.addView(hdr, lp(-1, -2, 20));

        LinearLayout tiles = new LinearLayout(this);
        int limit = Math.min(3, allDecks.size());
        for (int i = 0; i < limit; i++) {
            final Deck dk = allDecks.get(i);
            LinearLayout d = new LinearLayout(this);
            d.setOrientation(LinearLayout.VERTICAL);
            d.setGravity(Gravity.CENTER);
            d.setBackground(shape(WHITE, 16));
            d.setPadding(dp(6), dp(10), dp(6), dp(10));
            d.addView(tv(dk.icon, 26, DARK, false));
            TextView n = tv(dk.name, 12, DARK, true);
            n.setGravity(Gravity.CENTER);
            d.addView(n);
            d.setOnClickListener(v -> startStudy(dk.id));
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, dp(100), 1f);
            if (i < limit - 1) q.rightMargin = dp(8);
            tiles.addView(d, q);
        }
        if (limit > 0) p.addView(tiles, lp(-1, -2, 8));

        p.addView(btn("+  Add Flashcard", PU, WHITE, false, v -> showAdd()), lp(-1, dp(50), 20));
        show(p, 0);
    }

    LinearLayout stat(String n, String l) {
        LinearLayout c = card();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.addView(tv(n, 22, DARK, true));
        c.addView(tv(l, 14, DARK, false));
        return c;
    }

    // ---------- 3. MY DECKS ----------
    void showDecks() {
        LinearLayout p = page();
        LinearLayout hdr = new LinearLayout(this);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.addView(tv("My Decks", 20, DARK, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView add = tv("+", 22, WHITE, true);
        add.setGravity(Gravity.CENTER);
        add.setBackground(shape(PU, 20));
        add.setOnClickListener(v -> showCreateDeckDialog());
        hdr.addView(add, new LinearLayout.LayoutParams(dp(36), dp(36)));
        p.addView(hdr);

        LinearLayout chips = new LinearLayout(this);
        for (int i = 0; i < CATEGORIES.length; i++) {
            final int k = i;
            TextView c = tv(CATEGORIES[i], 13, filter == i ? WHITE : DARK, true);
            c.setBackground(shape(filter == i ? PU : WHITE, 20));
            c.setPadding(dp(14), dp(8), dp(14), dp(8));
            c.setOnClickListener(v -> {
                filter = k;
                showDecks();
            });
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-2, -2);
            q.rightMargin = dp(8);
            chips.addView(c, q);
        }
        p.addView(chips, lp(-2, -2, 14));

        List<Deck> decks = db.getDecks(CATEGORIES[filter]);
        if (decks.isEmpty()) {
            p.addView(tv("No decks in this category yet.", 14, DARK, false), lp(-1, -2, 20));
        } else {
            for (final Deck dk : decks) {
                int count = db.getCardCountForDeck(dk.id);
                LinearLayout r = card();
                r.setOrientation(LinearLayout.HORIZONTAL);
                r.setGravity(Gravity.CENTER_VERTICAL);
                TextView ic = tv(dk.icon, 24, DARK, false);
                ic.setGravity(Gravity.CENTER);
                ic.setBackground(shape(BG, 14));
                r.addView(ic, new LinearLayout.LayoutParams(dp(56), dp(56)));

                LinearLayout tx = new LinearLayout(this);
                tx.setOrientation(LinearLayout.VERTICAL);
                tx.setPadding(dp(14), 0, 0, 0);
                tx.addView(tv(dk.name, 16, DARK, true));
                tx.addView(tv(count + " cards \u2022 " + dk.category, 14, DARK, false));
                r.addView(tx);

                r.setOnClickListener(v -> startStudy(dk.id));
                p.addView(r, lp(-1, -2, 12));
            }
        }
        show(p, 1);
    }

    void showCreateDeckDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(16), dp(20), dp(8));

        final EditText nameInput = new EditText(this);
        nameInput.setHint("Deck name");
        box.addView(nameInput);

        final Spinner catSpinner = new Spinner(this);
        catSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, NEW_DECK_CATS));
        box.addView(catSpinner, lp(-1, dp(48), 12));

        new AlertDialog.Builder(this)
                .setTitle("Create New Deck")
                .setView(box)
                .setPositiveButton("Create", (d, w) -> {
                    String name = nameInput.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Enter a deck name.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String cat = NEW_DECK_CATS[catSpinner.getSelectedItemPosition()];
                    String icon = DECK_ICONS[db.getDecks("All").size() % DECK_ICONS.length];
                    db.addDeck(name, cat, icon);
                    showDecks();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------- 4. ADD FLASHCARD ----------
    void showAdd() {
        final List<Deck> decks = db.getDecks("All");
        if (decks.isEmpty()) {
            Toast.makeText(this, "Create a deck first.", Toast.LENGTH_SHORT).show();
            showDecks();
            return;
        }
        String[] deckNames = new String[decks.size()];
        for (int i = 0; i < decks.size(); i++) deckNames[i] = decks.get(i).icon + "  " + decks.get(i).name;

        LinearLayout p = page();
        p.addView(tv("Add Flashcard", 20, DARK, true));
        p.addView(tv("Select Deck", 14, DARK, true), lp(-2, -2, 16));

        final Spinner sp = new Spinner(this);
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, deckNames));
        sp.setBackground(shape(WHITE, 14));
        p.addView(sp, lp(-1, dp(52), 6));

        p.addView(tv("Question", 14, DARK, true), lp(-2, -2, 14));
        final EditText q = field("Enter question", 1);
        p.addView(q, lp(-1, -2, 6));

        p.addView(tv("Answer", 14, DARK, true), lp(-2, -2, 14));
        final EditText a = field("Enter answer", 3);
        p.addView(a, lp(-1, -2, 6));

        p.addView(btn("Save Card", PU, WHITE, false, v -> {
            String qt = q.getText().toString().trim();
            String at = a.getText().toString().trim();
            if (qt.isEmpty() || at.isEmpty()) {
                Toast.makeText(this, "Fill in both fields.", Toast.LENGTH_SHORT).show();
                return;
            }
            db.addCard(decks.get(sp.getSelectedItemPosition()).id, qt, at);
            Toast.makeText(this, "Card saved", Toast.LENGTH_SHORT).show();
            goTab(1);
        }), lp(-1, dp(50), 24));
        show(p, 1);
    }

    EditText field(String hint, int lines) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setMinLines(lines);
        e.setTextColor(DARK);
        e.setGravity(Gravity.TOP);
        e.setBackground(shape(WHITE, 14));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        return e;
    }

    // ---------- 5. STUDY / FLIP CARD ----------
    void startStudy(int deckId) {
        studyCards = db.getCardsForDeck(deckId);
        if (studyCards.isEmpty()) {
            Toast.makeText(this, "No cards in this deck yet.", Toast.LENGTH_SHORT).show();
            showAdd();
            return;
        }
        si = 0;
        knownCount = 0;
        back = false;
        flipping = false;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(topBar("Study Session", "1 / " + studyCards.size()));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(16), dp(20), dp(20));

        sBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        sBar.setMax(studyCards.size());
        sBar.setProgress(1);
        sBar.setProgressTintList(ColorStateList.valueOf(PU));
        body.addView(sBar, lp(-1, dp(10), 0));

        face = card();
        face.setGravity(Gravity.CENTER);
        face.setPadding(dp(24), dp(40), dp(24), dp(40));
        face.setCameraDistance(8000f * getResources().getDisplayMetrics().density);

        sIcon = tv("", 44, PU, false);
        sLabel = tv("", 14, PU, true);
        sText = tv("", 22, DARK, true);
        sText.setGravity(Gravity.CENTER);
        sHint = tv("", 13, PU, true);

        face.addView(sIcon);
        face.addView(sLabel, lp(-2, -2, 10));
        face.addView(sText, lp(-2, -2, 14));
        face.addView(sHint, lp(-2, -2, 20));
        applyFace();

        face.setOnClickListener(v -> {
            if (flipping) return;
            flipping = true;
            face.animate().rotationY(90).setDuration(180).withEndAction(() -> {
                back = !back;
                applyFace();
                face.setRotationY(-90);
                face.animate().rotationY(0).setDuration(180).withEndAction(() -> flipping = false).start();
            }).start();
        });

        body.addView(face, lp(-1, dp(360), 20));

        LinearLayout r = new LinearLayout(this);
        Button k = btn("\u2713 Known", GREEN, WHITE, false, v -> nextCard(true));
        Button n = btn("\u21BB Need Review", RED, WHITE, false, v -> nextCard(false));
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, dp(50), 1f);
        a.rightMargin = dp(12);
        r.addView(k, a);
        r.addView(n, new LinearLayout.LayoutParams(0, dp(50), 1f));
        body.addView(r, lp(-1, -2, 20));

        root.addView(body);
        show(root, -1);
    }

    void applyFace() {
        Flashcard current = studyCards.get(si);
        face.setBackground(shape(back ? PU : WHITE, 26));
        sIcon.setText(back ? "\uD83D\uDCA1" : "\uD83D\uDCBB");
        sLabel.setText(back ? "Answer" : "Question");
        sLabel.setTextColor(back ? 0xCCFFFFFF : PU);
        sText.setText(back ? current.answer : current.question);
        sText.setTextColor(back ? WHITE : DARK);
        sHint.setText(back ? "Tap to see question" : "Tap to flip");
        sHint.setTextColor(back ? 0xCCFFFFFF : PU);
    }

    void nextCard(boolean ok) {
        db.updateCardKnown(studyCards.get(si).id, ok);
        if (ok) knownCount++;
        if (si + 1 >= studyCards.size()) {
            showResults(knownCount, studyCards.size() - knownCount, -1);
            return;
        }
        si++;
        back = false;
        face.setRotationY(0);
        applyFace();
        sBar.setProgress(si + 1);
        sCount.setText((si + 1) + " / " + studyCards.size());
    }

    // ---------- 6. PROGRESS ----------
    void showResults(int ok, int bad, int t) {
        int total = ok + bad;
        int pct = total == 0 ? 0 : Math.round(ok * 100f / total);

        LinearLayout p = page();
        p.setGravity(Gravity.CENTER_HORIZONTAL);
        p.addView(tv("Progress", 20, DARK, true));
        p.addView(new Ring(this, pct, GREEN), lp(dp(150), dp(150), 16));

        LinearLayout row = new LinearLayout(this);
        row.addView(count("\u2714 " + ok, "Known", GREEN), new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        row.addView(count("\u2716 " + bad, "Review", RED), new LinearLayout.LayoutParams(0, -2, 1f));
        p.addView(row, lp(-1, -2, 20));

        p.addView(btn("Back to Home", PU, WHITE, false, v -> goTab(0)), lp(-1, dp(50), 24));
        show(p, t);
    }

    LinearLayout count(String n, String l, int c) {
        LinearLayout k = card();
        k.setGravity(Gravity.CENTER_HORIZONTAL);
        k.addView(tv(n, 22, c, true));
        k.addView(tv(l, 14, DARK, false));
        return k;
    }
}