package com.salaryhike.calculator;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Single-screen salary hike calculator.
 *
 * Written in plain Java 7 style on purpose (no lambdas / method references), so
 * the app builds with any dex toolchain and needs no desugaring.
 */
public class MainActivity extends Activity {

    private static final String DEFAULT_LOADING_TEXT = "16.81";

    private ScrollView scroller;
    private EditText etPrevTh;
    private EditText etPresTh;
    private EditText etPrevCtc;
    private EditText etLoading;
    private TextView tvAdvToggle;
    private TextView tvIncrement;
    private TextView tvThHike;
    private TextView tvNewCtc;
    private TextView tvCtcHike;
    private TextView tvBasis;
    private LinearLayout advBox;
    private LinearLayout cardResults;

    private boolean advancedOpen = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        scroller = (ScrollView) findViewById(R.id.scroller);
        etPrevTh = (EditText) findViewById(R.id.etPrevTh);
        etPresTh = (EditText) findViewById(R.id.etPresTh);
        etPrevCtc = (EditText) findViewById(R.id.etPrevCtc);
        etLoading = (EditText) findViewById(R.id.etLoading);
        tvAdvToggle = (TextView) findViewById(R.id.tvAdvToggle);
        tvIncrement = (TextView) findViewById(R.id.tvIncrement);
        tvThHike = (TextView) findViewById(R.id.tvThHike);
        tvNewCtc = (TextView) findViewById(R.id.tvNewCtc);
        tvCtcHike = (TextView) findViewById(R.id.tvCtcHike);
        tvBasis = (TextView) findViewById(R.id.tvBasis);
        advBox = (LinearLayout) findViewById(R.id.advBox);
        cardResults = (LinearLayout) findViewById(R.id.cardResults);

        findViewById(R.id.btnCalculate).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                calculate();
            }
        });

        findViewById(R.id.btnReset).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                reset();
            }
        });

        tvAdvToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleAdvanced();
            }
        });

        clearErrorWhileTyping(etPrevTh);
        clearErrorWhileTyping(etPresTh);
        clearErrorWhileTyping(etPrevCtc);
        clearErrorWhileTyping(etLoading);

        TextView.OnEditorActionListener goOnDone = new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    calculate();
                    return true;
                }
                return false;
            }
        };
        etPrevCtc.setOnEditorActionListener(goOnDone);
        etLoading.setOnEditorActionListener(goOnDone);
    }

    // ------------------------------------------------------------------
    //  Actions
    // ------------------------------------------------------------------

    private void calculate() {
        hideKeyboard();

        Double prevTh = readAmount(etPrevTh);
        Double presTh = readAmount(etPresTh);
        Double prevCtc = readAmount(etPrevCtc);
        Double loading = readLoading();

        if (prevTh == null || presTh == null || prevCtc == null || loading == null) {
            cardResults.setVisibility(View.GONE);
            focusFirstError();
            return;
        }

        // A CTC can never be less than what actually reaches the bank account.
        if (prevCtc.doubleValue() < prevTh.doubleValue() * 12d) {
            etPrevCtc.setError(getString(R.string.err_ctc_low));
            etPrevCtc.requestFocus();
            cardResults.setVisibility(View.GONE);
            return;
        }

        HikeCalculator r = new HikeCalculator(prevTh.doubleValue(), presTh.doubleValue(),
                prevCtc.doubleValue(), loading.doubleValue());

        boolean up = r.monthlyIncrement >= 0d;
        int goodColour = getResources().getColor(R.color.positive);
        int badColour = getResources().getColor(R.color.negative);

        tvIncrement.setText(HikeCalculator.inr(r.monthlyIncrement));
        tvIncrement.setTextColor(up ? goodColour : badColour);

        tvThHike.setText(HikeCalculator.pct(r.takeHomeHikePct));
        tvThHike.setTextColor(up ? goodColour : badColour);

        tvNewCtc.setText(HikeCalculator.inr(r.newCtc));

        tvCtcHike.setText(HikeCalculator.pct(r.ctcHikePct));
        tvCtcHike.setTextColor(r.ctcIncrease >= 0d
                ? getResources().getColor(R.color.primary) : badColour);

        tvBasis.setText(r.basis());

        cardResults.setVisibility(View.VISIBLE);
        scroller.post(new Runnable() {
            @Override
            public void run() {
                scroller.smoothScrollTo(0, cardResults.getTop());
            }
        });
    }

    private void reset() {
        hideKeyboard();

        etPrevTh.setText("");
        etPresTh.setText("");
        etPrevCtc.setText("");
        etLoading.setText(DEFAULT_LOADING_TEXT);

        etPrevTh.setError(null);
        etPresTh.setError(null);
        etPrevCtc.setError(null);
        etLoading.setError(null);

        tvIncrement.setText("—");
        tvThHike.setText("—");
        tvNewCtc.setText("—");
        tvCtcHike.setText("—");
        tvBasis.setText("—");

        cardResults.setVisibility(View.GONE);

        if (advancedOpen) {
            toggleAdvanced();
        }

        etPrevTh.requestFocus();
        scroller.smoothScrollTo(0, 0);
    }

    private void toggleAdvanced() {
        advancedOpen = !advancedOpen;
        advBox.setVisibility(advancedOpen ? View.VISIBLE : View.GONE);
        tvAdvToggle.setText(advancedOpen
                ? "▾  " + getString(R.string.adv_show)
                : "▸  " + getString(R.string.adv_show));
    }

    // ------------------------------------------------------------------
    //  Input handling
    // ------------------------------------------------------------------

    /** Reads a money field. Returns null (and flags the field) when invalid. */
    private Double readAmount(EditText field) {
        String raw = field.getText().toString().trim()
                .replace(",", "")
                .replace("₹", "")
                .replace(" ", "");

        if (raw.length() == 0) {
            field.setError(getString(R.string.err_empty));
            return null;
        }

        double value;
        try {
            value = Double.parseDouble(raw);
        } catch (NumberFormatException ex) {
            field.setError(getString(R.string.err_number));
            return null;
        }

        if (Double.isNaN(value) || Double.isInfinite(value)) {
            field.setError(getString(R.string.err_number));
            return null;
        }
        if (value <= 0d) {
            field.setError(getString(R.string.err_positive));
            return null;
        }

        field.setError(null);
        return Double.valueOf(value);
    }

    /** Employer-cost loading. Blank falls back to the statutory default. */
    private Double readLoading() {
        String raw = etLoading.getText().toString().trim().replace("%", "").replace(" ", "");
        if (raw.length() == 0) {
            return Double.valueOf(HikeCalculator.DEFAULT_LOADING_PCT);
        }

        double value;
        try {
            value = Double.parseDouble(raw);
        } catch (NumberFormatException ex) {
            etLoading.setError(getString(R.string.err_loading));
            return null;
        }

        if (Double.isNaN(value) || value < 0d || value > 100d) {
            etLoading.setError(getString(R.string.err_loading));
            return null;
        }

        etLoading.setError(null);
        return Double.valueOf(value);
    }

    private void focusFirstError() {
        EditText[] fields = new EditText[] { etPrevTh, etPresTh, etPrevCtc, etLoading };
        for (int i = 0; i < fields.length; i++) {
            if (fields[i].getError() != null) {
                if (fields[i] == etLoading && !advancedOpen) {
                    toggleAdvanced();
                }
                fields[i].requestFocus();
                return;
            }
        }
    }

    private static void clearErrorWhileTyping(final EditText field) {
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (field.getError() != null) {
                    field.setError(null);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused == null) {
            return;
        }
        InputMethodManager imm =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
        }
        focused.clearFocus();
    }
}
