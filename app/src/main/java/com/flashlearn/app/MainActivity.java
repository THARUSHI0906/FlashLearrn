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
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    static final int PU = 0xFF7A4BD8, DARK = 0xFF1E1B4B, BG = 0xFFF1ECFF,
            GREEN = 0xFF2E9E5B, RED = 0xFFE5483F, BLUE = 0xFF3B9BF0,
            PINK = 0xFFEF6FA8, ORANGE = 0xFFF59E42, WHITE = 0xFFFFFFFF;

    static final String[] CATEGORIES = {"All", "Study", "Languages", "Others"};
    static final String[] NEW_DECK_CATS = {"Study", "Languages", "Others"};
    static final int[] PALETTE = {PU, BLUE, PINK, GREEN, ORANGE};
    static final String[] DECK_ICONS = {"\uD83D\uDCDA", "\uD83D\uDCBB", "\uD83D\uDDC4", "\uD83C\uDDEB\uD83C\uDDF7", "\uD83C\uDFAF"};

    FlashLearnDbHelper db;
    FrameLayout content;
    LinearLayout nav;
    String currentUser = "Learner";
    boolean registerMode = false;
    int tab = 0, filter = 0, pickedColor = 0;
    Handler handler = new Handler(Looper.getMainLooper());
    private Runnable splashRunnable;

    // Study state
    List<Flashcard> studyCards = new ArrayList<>();
    int si, knownCount;
    boolean back, flipping;
    TextView sIcon, sLabel, sText, sHint, sCount;
    LinearLayout face;
    ProgressBar sBar;

    // Auto-generated Quiz state
    static class QuizItem {
        String question;
        String[] options;
        int correctIndex;

        QuizItem(String question, String[] options, int correctIndex) {
            this.question = question;
            this.options = options;
            this.correctIndex = correctIndex;
        }
    }

    List<QuizItem> quizItems = new ArrayList<>();
    int qi, sel = -1, score;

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
        String[] names = {"Home", "Decks", "Progress", "More"};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            TextView t = tv(names[i], 13, DARK, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(14), 0, dp(14));
            t.setOnClickListener(v -> goTab(k));
            nav.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(nav);

        setContentView(root);
        showSplash();
    }

    @Override
    protected void onDestroy() {
        if (splashRunnable != null) {
            handler.removeCallbacks(splashRunnable);
        }
        handler.removeCallbacksAndMessages(null);
        if (db != null) db.close();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (tab > 0 && tab < 4) goTab(0);
        else super.onBackPressed();
    }

    // ---------- UI Helpers ----------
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
        else if (i == 2) {
            int total = db.getTotalCardsCount();
            int known = db.getKnownCardsCount();
            showResults(known, Math.max(0, total - known), 2);
        } else {
            LinearLayout p = page();
            p.addView(tv("FlashLearn Offline Study", 20, DARK, true));
            p.addView(tv("Logged in as: " + currentUser, 14, DARK, true), lp(-1, -2, 10));
            p.addView(tv("100% offline SQLite storage enabled. No login required.", 14, DARK, false), lp(-1, -2, 6));
            p.addView(btn("Logout", RED, WHITE, false, v -> confirmLogout()), lp(-1, dp(50), 20));
            p.addView(btn("Back to Home", PU, WHITE, true, v -> goTab(0)), lp(-1, dp(50), 10));
            show(p, 3);
        }
    }

    void showTopMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "User: " + currentUser).setEnabled(false);
        popup.getMenu().add(0, 2, 1, "Logout");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 2) {
                confirmLogout();
                return true;
            }
            return false;
        });
        popup.show();
    }

    void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to log out from " + currentUser + "?")
                .setPositiveButton("Logout", (d, w) -> {
                    currentUser = "Learner";
                    registerMode = false;
                    Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show();
                    showAuth();
                })
                .setNegativeButton("Cancel", null)
                .show();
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

    // ---------- 0. LOGIN / REGISTER ----------
    void showAuth() {
        LinearLayout p = page();
        p.setGravity(Gravity.CENTER_HORIZONTAL);
        p.addView(tv("\uD83D\uDCD6", 56, PU, false), lp(-2, -2, 24));
        p.addView(tv("FlashLearn", 30, DARK, true), lp(-2, -2, 6));
        p.addView(tv(registerMode ? "Create your account" : "Sign in to continue (Demo: student / 1234)", 13, DARK, false), lp(-2, -2, 6));

        LinearLayout form = card();
        final EditText uInput = new EditText(this);
        uInput.setHint("Username");
        uInput.setTextColor(DARK);
        uInput.setBackground(shape(BG, 12));
        uInput.setPadding(dp(14), dp(12), dp(14), dp(12));
        form.addView(uInput);

        final EditText pInput = new EditText(this);
        pInput.setHint("Password");
        pInput.setTextColor(DARK);
        pInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pInput.setBackground(shape(BG, 12));
        pInput.setPadding(dp(14), dp(12), dp(14), dp(12));
        form.addView(pInput, lp(-1, -2, 12));

        p.addView(form, lp(-1, -2, 24));

        p.addView(btn(registerMode ? "Register" : "Login", PU, WHITE, false, v -> {
            String u = uInput.getText().toString().trim();
            String pw = pInput.getText().toString().trim();
            if (u.isEmpty() || pw.isEmpty()) {
                Toast.makeText(this, "Enter username and password.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (registerMode) {
                if (db.registerUser(u, pw)) {
                    currentUser = u;
                    Toast.makeText(this, "Account created! Welcome " + u, Toast.LENGTH_SHORT).show();
                    showHome();
                } else {
                    Toast.makeText(this, "Username already exists.", Toast.LENGTH_SHORT).show();
                }
            } else {
                if (db.loginUser(u, pw)) {
                    currentUser = u;
                    Toast.makeText(this, "Welcome back, " + u + "!", Toast.LENGTH_SHORT).show();
                    showHome();
                } else {
                    Toast.makeText(this, "Invalid username or password.", Toast.LENGTH_SHORT).show();
                }
            }
        }), lp(-1, dp(50), 20));

        p.addView(btn(registerMode ? "Already have an account? Login" : "New here? Register",
                WHITE, PU, true, v -> {
                    registerMode = !registerMode;
                    showAuth();
                }), lp(-1, dp(50), 10));

        show(p, -1);
    }

    // ---------- 1. SPLASH ----------
    void showSplash() {
        FrameLayout container = new FrameLayout(this);
        container.setMinimumHeight(getResources().getDisplayMetrics().heightPixels);

        GradientDrawable gradBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF6B3FD1, 0xFF8B5CF6, 0xFFE6DCFF}
        );
        container.setBackground(gradBg);

        View orbTop = new View(this);
        orbTop.setBackground(shape(0x26FFFFFF, 999));
        FrameLayout.LayoutParams orbTopLp = new FrameLayout.LayoutParams(dp(220), dp(220));
        orbTopLp.gravity = Gravity.TOP | Gravity.END;
        orbTopLp.setMargins(0, -dp(60), -dp(60), 0);
        container.addView(orbTop, orbTopLp);

        View orbBottom = new View(this);
        orbBottom.setBackground(shape(0x20FFFFFF, 999));
        FrameLayout.LayoutParams orbBottomLp = new FrameLayout.LayoutParams(dp(260), dp(260));
        orbBottomLp.gravity = Gravity.BOTTOM | Gravity.START;
        orbBottomLp.setMargins(-dp(80), 0, 0, -dp(80));
        container.addView(orbBottom, orbBottomLp);

        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setGravity(Gravity.CENTER);
        p.setPadding(dp(28), dp(36), dp(28), dp(36));

        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(shape(WHITE, 28));
        iconBox.setElevation(dp(8));
        iconBox.addView(tv("\uD83D\uDCD6", 54, PU, false));
        p.addView(iconBox, new LinearLayout.LayoutParams(dp(104), dp(104)));

        TextView pill = tv("\u2728  OFFLINE STUDY & AUTO QUIZ", 11, WHITE, true);
        pill.setBackground(shape(0x33FFFFFF, 20));
        pill.setPadding(dp(14), dp(6), dp(14), dp(6));
        p.addView(pill, lp(-2, -2, 18));

        TextView title = tv("FlashLearn", 38, WHITE, true);
        p.addView(title, lp(-2, -2, 12));

        TextView tag = tv("Learn Smart.\nRemember More.", 17, 0xF2FFFFFF, false);
        tag.setGravity(Gravity.CENTER);
        p.addView(tag, lp(-2, -2, 8));

        ProgressBar loader = new ProgressBar(this);
        loader.setIndeterminateTintList(ColorStateList.valueOf(WHITE));
        p.addView(loader, lp(-2, -2, 32));

        TextView foot = tv("Built for quick daily revision", 12, 0xCCFFFFFF, false);
        p.addView(foot, lp(-2, -2, 14));

        p.setAlpha(0f);
        p.setTranslationY(dp(24));
        p.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(750)
                .start();

        FrameLayout.LayoutParams centerLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        centerLp.gravity = Gravity.CENTER;
        container.addView(p, centerLp);

        show(container, -1);

        splashRunnable = () -> {
            if (tab == -1) showAuth();
        };
        handler.postDelayed(splashRunnable, 3600);
    }

    // ---------- 2. HOME ----------
    void showHome() {
        List<Deck> allDecks = db.getDecks("All");
        int totalCards = db.getTotalCardsCount();
        int knownCards = db.getKnownCardsCount();
        int pct = totalCards == 0 ? 0 : Math.round(knownCards * 100f / totalCards);

        LinearLayout p = page();

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout greet = new LinearLayout(this);
        greet.setOrientation(LinearLayout.VERTICAL);
        greet.addView(tv("Hello, " + currentUser + "! \uD83D\uDC4B", 24, DARK, true));
        greet.addView(tv("Keep going with your studies!", 14, DARK, false));
        topRow.addView(greet, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView menuBtn = tv("\u22EE", 24, DARK, true);
        menuBtn.setPadding(dp(12), dp(4), dp(4), dp(4));
        menuBtn.setOnClickListener(this::showTopMenu);
        topRow.addView(menuBtn);
        p.addView(topRow);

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
            d.setBackground(shape(dk.color, 16));
            d.setPadding(dp(6), dp(10), dp(6), dp(10));
            d.addView(tv(dk.icon, 26, WHITE, false));
            TextView n = tv(dk.name, 12, WHITE, true);
            n.setGravity(Gravity.CENTER);
            d.addView(n);
            d.setOnClickListener(v -> startStudy(dk.id));
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, dp(100), 1f);
            if (i < limit - 1) q.rightMargin = dp(8);
            tiles.addView(d, q);
        }
        if (limit > 0) p.addView(tiles, lp(-1, -2, 8));

        p.addView(btn("+  Add Flashcard", PU, WHITE, false, v -> showAdd()), lp(-1, dp(50), 16));
        p.addView(btn("Take Auto Quiz", WHITE, PU, true, v -> {
            generateQuizQuestions();
            qi = 0;
            sel = -1;
            score = 0;
            showQuiz();
        }), lp(-1, dp(50), 10));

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
            p.addView(tv("No decks in this category yet. Tap + to create one.", 14, DARK, false), lp(-1, -2, 20));
        } else {
            for (final Deck dk : decks) {
                int count = db.getCardCountForDeck(dk.id);
                LinearLayout r = card();
                r.setOrientation(LinearLayout.HORIZONTAL);
                r.setGravity(Gravity.CENTER_VERTICAL);
                TextView ic = tv(dk.icon, 24, WHITE, false);
                ic.setGravity(Gravity.CENTER);
                ic.setBackground(shape(dk.color, 14));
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
        nameInput.setHint("Deck name (e.g. Biology)");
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
                    int color = PALETTE[db.getDecks("All").size() % PALETTE.length];
                    String icon = DECK_ICONS[db.getDecks("All").size() % DECK_ICONS.length];
                    db.addDeck(name, cat, color, icon);
                    Toast.makeText(this, "Deck created", Toast.LENGTH_SHORT).show();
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

        p.addView(tv("Question / Term", 14, DARK, true), lp(-2, -2, 14));
        final EditText q = field("e.g. What is IP address?", 1);
        p.addView(q, lp(-1, -2, 6));

        p.addView(tv("Answer / Definition", 14, DARK, true), lp(-2, -2, 14));
        final EditText a = field("e.g. Unique numerical label...", 3);
        p.addView(a, lp(-1, -2, 6));

        p.addView(tv("Choose Color", 14, DARK, true), lp(-2, -2, 14));
        final TextView[] dots = new TextView[PALETTE.length];
        LinearLayout row = new LinearLayout(this);
        for (int i = 0; i < PALETTE.length; i++) {
            final int k = i;
            TextView d = tv(i == pickedColor ? "\u2713" : "", 16, WHITE, true);
            d.setGravity(Gravity.CENTER);
            d.setBackground(shape(PALETTE[i], 20));
            d.setOnClickListener(v -> {
                pickedColor = k;
                for (int j = 0; j < PALETTE.length; j++) dots[j].setText(j == k ? "\u2713" : "");
            });
            dots[i] = d;
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(40), dp(40));
            l.rightMargin = dp(14);
            row.addView(d, l);
        }
        p.addView(row, lp(-2, -2, 8));

        p.addView(btn("Save Card", PU, WHITE, false, v -> saveCard(decks.get(sp.getSelectedItemPosition()).id, q, a, true)), lp(-1, dp(50), 24));
        p.addView(btn("Add Another Card", WHITE, PU, true, v -> saveCard(decks.get(sp.getSelectedItemPosition()).id, q, a, false)), lp(-1, dp(50), 10));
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

    void saveCard(int deckId, EditText q, EditText a, boolean close) {
        String qt = q.getText().toString().trim();
        String at = a.getText().toString().trim();
        if (qt.isEmpty() || at.isEmpty()) {
            Toast.makeText(this, "Fill in both the question and the answer.", Toast.LENGTH_SHORT).show();
            return;
        }
        db.addCard(deckId, qt, at);
        Toast.makeText(this, "Card saved to SQLite", Toast.LENGTH_SHORT).show();
        if (close) goTab(1);
        else {
            q.setText("");
            a.setText("");
        }
    }

    // ---------- 5. STUDY / FLIP CARD ----------
    void startStudy(int deckId) {
        studyCards = deckId < 0 ? db.getAllCards() : db.getCardsForDeck(deckId);
        if (studyCards.isEmpty()) {
            Toast.makeText(this, "This deck has no cards yet. Add a flashcard first.", Toast.LENGTH_SHORT).show();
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
        face.setCameraDistance(8000 * getResources().getDisplayMetrics().density);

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

        body.addView(btn("Skip", PU, WHITE, false, v -> nextCard(false)), lp(-1, dp(50), 10));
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
        sHint.setText(back ? "Tap to see question" : "\uD83D\uDC46 Tap to flip");
        sHint.setTextColor(back ? 0xCCFFFFFF : PU);
    }

    void nextCard(boolean ok) {
        Flashcard current = studyCards.get(si);
        db.updateCardKnown(current.id, ok);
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

    // ---------- 6. AUTO-GENERATED QUIZ ----------
    void generateQuizQuestions() {
        quizItems.clear();
        List<Flashcard> all = db.getAllCards();
        List<Flashcard> shuffled = new ArrayList<>(all);
        Collections.shuffle(shuffled);

        String[] fallbackDistractors = {
                "Random memory address",
                "Hardware signal voltage",
                "Temporary cache file",
                "Network routing protocol"
        };

        int maxQ = Math.min(5, shuffled.size());
        for (int i = 0; i < maxQ; i++) {
            Flashcard target = shuffled.get(i);
            List<String> pool = new ArrayList<>();
            pool.add(target.answer);

            for (Flashcard other : all) {
                if (other.id != target.id && !pool.contains(other.answer)) {
                    pool.add(other.answer);
                    if (pool.size() == 4) break;
                }
            }
            for (String fb : fallbackDistractors) {
                if (pool.size() == 4) break;
                if (!pool.contains(fb)) pool.add(fb);
            }

            Collections.shuffle(pool);
            String[] opts = pool.toArray(new String[0]);
            int correctIdx = opts.length - 1;
            for (int j = 0; j < opts.length; j++) {
                if (opts[j].equals(target.answer)) {
                    correctIdx = j;
                    break;
                }
            }
            quizItems.add(new QuizItem(target.question, opts, correctIdx));
        }
    }

    void showQuiz() {
        if (quizItems.isEmpty()) {
            Toast.makeText(this, "Add flashcards first to generate a quiz.", Toast.LENGTH_SHORT).show();
            showAdd();
            return;
        }
        QuizItem q = quizItems.get(qi);
        LinearLayout p = page();
        TextView hd = tv("Auto Quiz \u2022 Question " + (qi + 1) + " of " + quizItems.size(), 14, DARK, true);
        hd.setGravity(Gravity.CENTER);
        p.addView(hd, new LinearLayout.LayoutParams(-1, -2));

        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(quizItems.size());
        bar.setProgress(qi + 1);
        bar.setProgressTintList(ColorStateList.valueOf(PU));
        p.addView(bar, lp(-1, dp(10), 8));

        LinearLayout qc = card();
        TextView qt = tv(q.question, 18, DARK, true);
        qt.setGravity(Gravity.CENTER);
        qc.addView(qt);
        p.addView(qc, lp(-1, -2, 20));

        for (int i = 0; i < q.options.length; i++) {
            final int k = i;
            LinearLayout o = card();
            o.addView(tv((sel == k ? "\u25C9   " : "\u25CB   ") + q.options[i], 15, sel == k ? PU : DARK, sel == k));
            o.setOnClickListener(v -> {
                sel = k;
                showQuiz();
            });
            p.addView(o, lp(-1, -2, 10));
        }

        boolean last = qi + 1 == quizItems.size();
        p.addView(btn(last ? "Finish" : "Next \u2192", PU, WHITE, false, v -> {
            if (sel < 0) {
                Toast.makeText(this, "Choose an answer first.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (sel == q.correctIndex) score++;
            if (last) {
                showResults(score, quizItems.size() - score, -1);
                return;
            }
            qi++;
            sel = -1;
            showQuiz();
        }), lp(-1, dp(50), 24));
        show(p, -1);
    }

    // ---------- 7. MARKS & PROGRESS ----------
    void showResults(int ok, int bad, int t) {
        int total = ok + bad;
        int pct = total == 0 ? 0 : Math.round(ok * 100f / total);

        LinearLayout p = page();
        p.setGravity(Gravity.CENTER_HORIZONTAL);
        p.addView(tv("Marks & Progress", 20, DARK, true));
        p.addView(new Ring(this, pct, GREEN), lp(dp(150), dp(150), 16));
        p.addView(tv("Great Work! \uD83C\uDF89", 20, DARK, true), lp(-2, -2, 12));

        LinearLayout row = new LinearLayout(this);
        row.addView(count("\u2714 " + ok, "Known / Correct", GREEN), new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        row.addView(count("\u2716 " + bad, "Review / Incorrect", RED), new LinearLayout.LayoutParams(0, -2, 1f));
        p.addView(row, lp(-1, -2, 16));

        p.addView(tv("Study Activity", 16, DARK, true), lp(-2, -2, 20));
        LinearLayout chart = card();
        chart.setOrientation(LinearLayout.HORIZONTAL);
        chart.setGravity(Gravity.BOTTOM);
        String[] days = {"Mon", "Tue", "Wed", "Thu", "Fri"};
        float[] hs = {.3f, .5f, .55f, .7f, .9f};
        for (int i = 0; i < 5; i++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            View bar = new View(this);
            bar.setBackground(shape(PU, 6));
            col.addView(bar, new LinearLayout.LayoutParams(dp(22), (int) (dp(80) * hs[i])));
            col.addView(tv(days[i], 12, DARK, false), lp(-2, -2, 6));
            chart.addView(col, new LinearLayout.LayoutParams(0, dp(110), 1f));
        }
        p.addView(chart, lp(-1, -2, 8));

        p.addView(btn("Back to Home", PU, WHITE, false, v -> goTab(0)), lp(-1, dp(50), 20));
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