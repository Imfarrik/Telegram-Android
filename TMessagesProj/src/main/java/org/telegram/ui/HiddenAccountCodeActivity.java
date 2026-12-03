package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.method.PasswordTransformationMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.HiddenAccounts;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CustomPhoneKeyboardView;
import org.telegram.ui.Components.LayoutHelper;

/** Code entry for hidden accounts: create a code (twice), change it, or open a hidden account by its code. */
public class HiddenAccountCodeActivity extends BaseFragment {

    /** Creating the code of a new hidden account, before login. */
    public static final int MODE_SETUP = 0;
    /** Changing the code of an existing hidden account. */
    public static final int MODE_CHANGE = 1;
    /** Opening a hidden account by its code. */
    public static final int MODE_OPEN = 2;

    private final int mode;
    private final int account;

    private CodeFieldContainer codeFieldContainer;
    private CustomPhoneKeyboardView keyboardView;
    private TextView titleView;
    private TextView subtitleView;
    private TextView errorView;

    private String firstCode;
    private boolean processing;

    /**
     * @param account for {@link #MODE_SETUP} the free account slot to log into, for {@link #MODE_CHANGE} the hidden account
     */
    public HiddenAccountCodeActivity(int mode, int account) {
        this.mode = mode;
        this.account = account;
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(false);
        actionBar.setCastShadows(false);
        actionBar.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        actionBar.setItemsColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), false);
        actionBar.setItemsBackgroundColor(Theme.getColor(Theme.key_actionBarWhiteSelector), false);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        final LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

        final ScrollView scrollView = new ScrollView(context);
        scrollView.setFillViewport(true);
        root.addView(scrollView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        scrollView.addView(content, LayoutHelper.createScroll(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP));

        final ImageView iconView = new ImageView(context);
        iconView.setScaleType(ImageView.ScaleType.CENTER);
        iconView.setImageResource(R.drawable.msg_secret);
        iconView.setColorFilter(new android.graphics.PorterDuffColorFilter(0xFFFFFFFF, android.graphics.PorterDuff.Mode.SRC_IN));
        iconView.setBackground(Theme.createCircleDrawable(dp(72), 0xFF5856D6));
        content.addView(iconView, LayoutHelper.createLinear(72, 72, Gravity.CENTER_HORIZONTAL, 0, 24, 0, 0));

        titleView = new TextView(context);
        titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setGravity(Gravity.CENTER);
        content.addView(titleView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 24, 20, 24, 0));

        subtitleView = new TextView(context);
        subtitleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText6));
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        subtitleView.setGravity(Gravity.CENTER);
        subtitleView.setLineSpacing(dp(2), 1f);
        content.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 32, 8, 32, 0));

        codeFieldContainer = new CodeFieldContainer(context) {
            @Override
            protected void processNextPressed() {
                postDelayed(HiddenAccountCodeActivity.this::processCode, 160);
            }
        };
        codeFieldContainer.setNumbersCount(HiddenAccounts.CODE_LENGTH, CodeFieldContainer.TYPE_PASSCODE);
        for (CodeNumberField f : codeFieldContainer.codeField) {
            f.setShowSoftInputOnFocusCompat(false);
            f.setTransformationMethod(PasswordTransformationMethod.getInstance());
            f.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 24);
            f.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    keyboardView.setEditText(f);
                    keyboardView.setDispatchBackWhenEmpty(true);
                }
            });
        }
        content.addView(codeFieldContainer, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 40, 28, 40, 0));

        errorView = new TextView(context);
        errorView.setTextColor(Theme.getColor(Theme.key_text_RedRegular));
        errorView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        errorView.setGravity(Gravity.CENTER);
        errorView.setVisibility(View.INVISIBLE);
        content.addView(errorView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 32, 16, 32, 16));

        keyboardView = new CustomPhoneKeyboardView(context);
        root.addView(keyboardView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, CustomPhoneKeyboardView.KEYBOARD_HEIGHT_DP));

        updateTexts();

        final FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.addView(root, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        fragmentView = frameLayout;
        return fragmentView;
    }

    private void updateTexts() {
        if (mode == MODE_OPEN) {
            titleView.setText(getString(R.string.HiddenAccountEnterCode));
            subtitleView.setVisibility(View.GONE);
        } else if (firstCode == null) {
            titleView.setText(getString(R.string.HiddenAccountCreateCode));
            subtitleView.setText(getString(R.string.HiddenAccountCreateCodeInfo));
        } else {
            titleView.setText(getString(R.string.HiddenAccountConfirmCode));
            subtitleView.setText(getString(R.string.HiddenAccountCreateCodeInfo));
        }
    }

    @Override
    public void onTransitionAnimationEnd(boolean isOpen, boolean backward) {
        if (isOpen && codeFieldContainer != null) {
            codeFieldContainer.codeField[0].requestFocus();
        }
    }

    private void clearCode() {
        for (CodeNumberField f : codeFieldContainer.codeField) {
            f.setText("");
        }
        codeFieldContainer.codeField[0].requestFocus();
    }

    private void showError(String error) {
        if (error != null) {
            errorView.setText(error);
            errorView.setVisibility(View.VISIBLE);
        } else {
            errorView.setVisibility(View.INVISIBLE);
        }
        AndroidUtilities.shakeViewSpring(codeFieldContainer, 10, () -> AndroidUtilities.runOnUIThread(this::clearCode));
        try {
            codeFieldContainer.performHapticFeedback(android.view.HapticFeedbackConstants.REJECT);
        } catch (Exception ignore) {
        }
    }

    private void processCode() {
        if (processing || getParentActivity() == null) {
            return;
        }
        final String code = codeFieldContainer.getCode();
        if (code.length() != HiddenAccounts.CODE_LENGTH) {
            return;
        }
        if (mode == MODE_OPEN) {
            final int hidden = HiddenAccounts.findAccountByCode(code, false);
            if (hidden < 0) {
                // a wrong code looks like any other error, nothing tells a hidden account exists
                if (HiddenAccounts.registerWrongCode()) {
                    processing = true;
                    AndroidUtilities.hideKeyboard(fragmentView);
                    finishFragment();
                    return;
                }
                showError(null);
                return;
            }
            HiddenAccounts.resetWrongCodes();
            processing = true;
            AndroidUtilities.hideKeyboard(fragmentView);
            HiddenAccounts.open(hidden);
            finishFragment();
            return;
        }
        if (firstCode == null) {
            if (HiddenAccounts.isCodeTaken(code, mode == MODE_CHANGE ? account : -1)) {
                showError(getString(R.string.HiddenAccountCodeTaken));
                return;
            }
            firstCode = code;
            errorView.setVisibility(View.INVISIBLE);
            updateTexts();
            clearCode();
            return;
        }
        if (!firstCode.equals(code)) {
            firstCode = null;
            updateTexts();
            showError(getString(R.string.HiddenAccountCodesDontMatch));
            return;
        }
        processing = true;
        if (mode == MODE_CHANGE) {
            HiddenAccounts.setCode(account, code);
            finishFragment();
            final BaseFragment last = getParentLayout() != null ? getParentLayout().getLastFragment() : null;
            if (last != null) {
                BulletinFactory.of(last).createSimpleBulletin(R.raw.contact_check, getString(R.string.HiddenAccountCodeChanged)).show();
            }
        } else {
            final HiddenAccounts.Setup setup = new HiddenAccounts.Setup();
            setup.code = code;
            presentFragment(new HiddenAccountSettingsActivity(account, setup), true);
        }
    }

    @Override
    public boolean isLightStatusBar() {
        return AndroidUtilities.computePerceivedBrightness(Theme.getColor(Theme.key_windowBackgroundWhite)) > 0.721f;
    }
}
