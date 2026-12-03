package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import org.telegram.ui.Components.ForegroundDetector;
import org.telegram.ui.LaunchActivity;

import java.security.MessageDigest;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Accounts that are hidden on this device only. A hidden account is not listed anywhere (account lists,
 * switchers, app badge) until it is opened with its own code, either on the passcode lock screen or by
 * holding the Settings / Profile tab. The server does not know about it.
 */
public final class HiddenAccounts {

    public static final int CODE_LENGTH = 4;

    public static final int NOTIFY_GENERIC = 0;
    public static final int NOTIFY_NORMAL = 1;
    public static final int NOTIFY_NONE = 2;

    public static final int[] IDLE_LOCK_MINUTES = {0, 1, 5, 15, 60};

    private static final int PBKDF2_ITERATIONS = 10000;
    private static final String PREFS = "hidden_accounts";
    private static final String PENDING = "p_";

    /** Parameters chosen before the account is logged in, applied once login succeeds. */
    public static class Setup {
        public String code;
        public boolean openFromLockScreen = true;
        public boolean openFromTab = true;
        public int notifyMode = NOTIFY_GENERIC;
        public boolean lockOnBackground = true;
        public int lockIdleMinutes = 5;
    }

    private static volatile int unlockedAccount = -1;
    private static long lastActivityTime;
    private static boolean listenerAdded;

    private HiddenAccounts() {
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // region state

    public static boolean isHidden(int account) {
        return prefs().getBoolean("hidden" + account, false);
    }

    /** True when the account may be shown in lists: it is not hidden, or it is the hidden account opened right now. */
    public static boolean isVisible(int account) {
        return !isHidden(account) || unlockedAccount == account;
    }

    public static boolean isLocked(int account) {
        return isHidden(account) && unlockedAccount != account;
    }

    public static boolean hasHiddenAccounts() {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (isHidden(a) && UserConfig.getInstance(a).isClientActivated()) {
                return true;
            }
        }
        return false;
    }

    public static int getUnlockedAccount() {
        return unlockedAccount;
    }

    public static boolean canOpenFromLockScreen(int account) {
        return prefs().getBoolean("open_lock" + account, true);
    }

    public static boolean canOpenFromTab(int account) {
        return prefs().getBoolean("open_tab" + account, true);
    }

    public static int getNotifyMode(int account) {
        return prefs().getInt("notify" + account, NOTIFY_GENERIC);
    }

    public static boolean lockOnBackground(int account) {
        return prefs().getBoolean("lock_bg" + account, true);
    }

    public static int getLockIdleMinutes(int account) {
        return prefs().getInt("lock_idle" + account, 5);
    }

    public static void setOpenFromLockScreen(int account, boolean value) {
        prefs().edit().putBoolean("open_lock" + account, value).apply();
    }

    public static void setOpenFromTab(int account, boolean value) {
        prefs().edit().putBoolean("open_tab" + account, value).apply();
    }

    public static void setNotifyMode(int account, int mode) {
        prefs().edit().putInt("notify" + account, mode).apply();
        NotificationsController.getInstance(account).updateBadge();
    }

    public static void setLockOnBackground(int account, boolean value) {
        prefs().edit().putBoolean("lock_bg" + account, value).apply();
    }

    public static void setLockIdleMinutes(int account, int minutes) {
        prefs().edit().putInt("lock_idle" + account, minutes).apply();
        touch();
    }

    /** Whether notification content (sender, text) of this account must be replaced by a generic text right now. */
    public static boolean hideNotificationContent(int account) {
        return isLocked(account) && getNotifyMode(account) != NOTIFY_NORMAL;
    }

    /** Whether notifications of this account must not be shown at all right now. */
    public static boolean muteNotifications(int account) {
        return isLocked(account) && getNotifyMode(account) == NOTIFY_NONE;
    }

    // endregion

    // region setup

    public static void setPending(int account, Setup setup) {
        final byte[] salt = new byte[16];
        Utilities.random.nextBytes(salt);
        prefs().edit()
            .putBoolean(PENDING + "set" + account, true)
            .putString(PENDING + "salt" + account, Utilities.bytesToHex(salt))
            .putString(PENDING + "hash" + account, hash(setup.code, salt))
            .putBoolean(PENDING + "open_lock" + account, setup.openFromLockScreen)
            .putBoolean(PENDING + "open_tab" + account, setup.openFromTab)
            .putInt(PENDING + "notify" + account, setup.notifyMode)
            .putBoolean(PENDING + "lock_bg" + account, setup.lockOnBackground)
            .putInt(PENDING + "lock_idle" + account, setup.lockIdleMinutes)
            .commit();
    }

    public static void clearPending(int account) {
        final SharedPreferences p = prefs();
        if (!p.getBoolean(PENDING + "set" + account, false)) {
            return;
        }
        p.edit()
            .remove(PENDING + "set" + account)
            .remove(PENDING + "salt" + account)
            .remove(PENDING + "hash" + account)
            .remove(PENDING + "open_lock" + account)
            .remove(PENDING + "open_tab" + account)
            .remove(PENDING + "notify" + account)
            .remove(PENDING + "lock_bg" + account)
            .remove(PENDING + "lock_idle" + account)
            .commit();
    }

    /** Called when login into {@code account} succeeded: turns the pending setup (if any) into a hidden account, opened. */
    public static void commitPending(int account) {
        final SharedPreferences p = prefs();
        if (!p.getBoolean(PENDING + "set" + account, false)) {
            return;
        }
        p.edit()
            .putBoolean("hidden" + account, true)
            .putString("salt" + account, p.getString(PENDING + "salt" + account, ""))
            .putString("hash" + account, p.getString(PENDING + "hash" + account, ""))
            .putBoolean("open_lock" + account, p.getBoolean(PENDING + "open_lock" + account, true))
            .putBoolean("open_tab" + account, p.getBoolean(PENDING + "open_tab" + account, true))
            .putInt("notify" + account, p.getInt(PENDING + "notify" + account, NOTIFY_GENERIC))
            .putBoolean("lock_bg" + account, p.getBoolean(PENDING + "lock_bg" + account, true))
            .putInt("lock_idle" + account, p.getInt(PENDING + "lock_idle" + account, 5))
            .commit();
        clearPending(account);
        unlock(account);
    }

    public static void setCode(int account, String code) {
        final byte[] salt = new byte[16];
        Utilities.random.nextBytes(salt);
        prefs().edit()
            .putString("salt" + account, Utilities.bytesToHex(salt))
            .putString("hash" + account, hash(code, salt))
            .apply();
    }

    /** Turns the hidden account into a regular one. */
    public static void makeVisible(int account) {
        remove(account);
        notifyChanged();
    }

    /** Forgets everything about the account being hidden (on logout or when made regular). */
    public static void remove(int account) {
        prefs().edit()
            .remove("hidden" + account)
            .remove("salt" + account)
            .remove("hash" + account)
            .remove("open_lock" + account)
            .remove("open_tab" + account)
            .remove("notify" + account)
            .remove("lock_bg" + account)
            .remove("lock_idle" + account)
            .apply();
        if (unlockedAccount == account) {
            unlockedAccount = -1;
        }
    }

    // endregion

    // region code

    /** Wrong codes in a row on the code screen after which all hidden accounts are logged out. */
    public static final int MAX_WRONG_CODES = 3;

    /**
     * Counts a wrong code typed on the code screen ("Switch Account" or holding the tab). The count survives closing the
     * screen and restarting the app; the {@link #MAX_WRONG_CODES}th wrong code in a row logs out every hidden account.
     * @return whether the hidden accounts were logged out
     */
    public static boolean registerWrongCode() {
        final SharedPreferences p = prefs();
        final int count = p.getInt("wrong_codes", 0) + 1;
        if (count < MAX_WRONG_CODES) {
            p.edit().putInt("wrong_codes", count).apply();
            return false;
        }
        p.edit().remove("wrong_codes").apply();
        logoutAll();
        return true;
    }

    /** A right code: the wrong code count starts over. */
    public static void resetWrongCodes() {
        prefs().edit().remove("wrong_codes").apply();
    }

    private static void logoutAll() {
        // leave an opened hidden account first, so the app is on a regular account when they go
        lock();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (isHidden(a) && UserConfig.getInstance(a).isClientActivated()) {
                MessagesController.getInstance(a).performLogout(1);
            }
        }
    }

    public static boolean checkCode(int account, String code) {
        if (code == null || !isHidden(account)) {
            return false;
        }
        final SharedPreferences p = prefs();
        final String salt = p.getString("salt" + account, null);
        final String hash = p.getString("hash" + account, null);
        if (salt == null || hash == null) {
            return false;
        }
        final String computed = hash(code, Utilities.hexToBytes(salt));
        return computed != null && MessageDigest.isEqual(computed.getBytes(), hash.getBytes());
    }

    /**
     * Returns the logged in hidden account opened by this code, or -1.
     * @param fromLockScreen whether the code was typed on the passcode lock screen (otherwise: tab hold)
     */
    public static int findAccountByCode(String code, boolean fromLockScreen) {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (!isHidden(a) || !UserConfig.getInstance(a).isClientActivated()) {
                continue;
            }
            if (fromLockScreen ? !canOpenFromLockScreen(a) : !canOpenFromTab(a)) {
                continue;
            }
            if (checkCode(a, code)) {
                return a;
            }
        }
        return -1;
    }

    /** Whether the code can not be used for a new hidden account: it is the app passcode or opens another hidden account. */
    public static boolean isCodeTaken(String code, int exceptAccount) {
        if (SharedConfig.passcodeHash.length() > 0 && SharedConfig.checkPasscode(code)) {
            return true;
        }
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (a != exceptAccount && isHidden(a) && checkCode(a, code)) {
                return true;
            }
        }
        return false;
    }

    private static String hash(String code, byte[] salt) {
        try {
            final PBEKeySpec spec = new PBEKeySpec(code.toCharArray(), salt, PBKDF2_ITERATIONS, 256);
            final SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
            return Utilities.bytesToHex(factory.generateSecret(spec).getEncoded());
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        }
    }

    // endregion

    // region open / lock

    /** Opens the hidden account: it becomes visible and the app switches to it. */
    public static void open(int account) {
        unlock(account);
        if (LaunchActivity.instance != null && UserConfig.selectedAccount != account) {
            LaunchActivity.instance.switchToAccount(account, true);
        }
    }

    private static void unlock(int account) {
        ensureListener();
        unlockedAccount = account;
        touch();
        scheduleIdleCheck();
        NotificationsController.getInstance(account).updateBadge();
        notifyChanged();
    }

    /** Closes the opened hidden account, switching to a visible account if it was the selected one. */
    public static void lock() {
        final int account = unlockedAccount;
        if (account < 0) {
            return;
        }
        unlockedAccount = -1;
        AndroidUtilities.cancelRunOnUIThread(idleCheck);
        if (UserConfig.selectedAccount == account && LaunchActivity.instance != null) {
            final int visible = getFirstVisibleAccount();
            if (visible >= 0) {
                LaunchActivity.instance.switchToAccount(visible, true);
            }
        }
        NotificationsController.getInstance(account).updateBadge();
        notifyChanged();
    }

    /**
     * Called when the app is about to switch to {@code account}: leaving the opened hidden account for any other one
     * closes it, so it is not left in the account lists of the account switched to.
     */
    public static void onSwitchingTo(int account) {
        final int opened = unlockedAccount;
        if (opened < 0 || opened == account) {
            return;
        }
        unlockedAccount = -1;
        AndroidUtilities.cancelRunOnUIThread(idleCheck);
        NotificationsController.getInstance(opened).updateBadge();
        notifyChanged();
    }

    /** Makes sure the account selected at start is not a closed hidden one. */
    public static int fixSelectedAccount(int selected) {
        if (!isLocked(selected)) {
            return selected;
        }
        final int visible = getFirstVisibleAccount();
        return visible >= 0 ? visible : selected;
    }

    /** First logged in account that is not hidden, or -1. */
    public static int getFirstVisibleAccount() {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated() && !isHidden(a)) {
                return a;
            }
        }
        return -1;
    }

    /** Called on user interaction to postpone the idle auto-lock. */
    public static void touch() {
        lastActivityTime = SystemClock.elapsedRealtime();
    }

    private static final Runnable idleCheck = HiddenAccounts::checkIdle;

    private static void scheduleIdleCheck() {
        AndroidUtilities.cancelRunOnUIThread(idleCheck);
        if (unlockedAccount >= 0) {
            AndroidUtilities.runOnUIThread(idleCheck, 15_000);
        }
    }

    private static void checkIdle() {
        final int account = unlockedAccount;
        if (account < 0) {
            return;
        }
        final int minutes = getLockIdleMinutes(account);
        if (minutes > 0 && SystemClock.elapsedRealtime() - lastActivityTime >= minutes * 60_000L) {
            lock();
        } else {
            scheduleIdleCheck();
        }
    }

    private static void ensureListener() {
        if (listenerAdded) {
            return;
        }
        final ForegroundDetector detector = ForegroundDetector.getInstance();
        if (detector == null) {
            return;
        }
        listenerAdded = true;
        detector.addListener(new ForegroundDetector.Listener() {
            @Override
            public void onBecameForeground() {
                if (unlockedAccount >= 0) {
                    checkIdle();
                }
            }

            @Override
            public void onBecameBackground() {
                final int account = unlockedAccount;
                if (account >= 0 && lockOnBackground(account)) {
                    lock();
                }
            }
        });
    }

    private static void notifyChanged() {
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.hiddenAccountsUpdated);
    }

    // endregion
}
