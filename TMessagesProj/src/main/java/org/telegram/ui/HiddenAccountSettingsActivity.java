package org.telegram.ui;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.HiddenAccounts;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/**
 * Hiding options of a hidden account. Used twice: while adding a hidden account (options are kept in a
 * {@link HiddenAccounts.Setup} and the screen ends with login), and to manage an existing hidden account.
 */
public class HiddenAccountSettingsActivity extends UniversalFragment implements NotificationCenter.NotificationCenterDelegate {

    private static final int ID_OPEN_LOCK = 1;
    private static final int ID_OPEN_TAB = 2;
    private static final int ID_NOTIFY_GENERIC = 3;
    private static final int ID_NOTIFY_NORMAL = 4;
    private static final int ID_NOTIFY_NONE = 5;
    private static final int ID_LOCK_BACKGROUND = 6;
    private static final int ID_LOCK_IDLE = 7;
    private static final int ID_LOGIN = 8;
    private static final int ID_CHANGE_CODE = 9;
    private static final int ID_MAKE_REGULAR = 10;
    private static final int ID_REMOVE = 11;
    private static final int ID_CLOSE = 12;

    private final int account;
    /** Not null while adding a new hidden account. */
    private final HiddenAccounts.Setup setup;

    /** Manage an existing hidden account. */
    public HiddenAccountSettingsActivity(int account) {
        this(account, null);
    }

    /** Options of a hidden account being added into the free slot {@code account}. */
    public HiddenAccountSettingsActivity(int account, HiddenAccounts.Setup setup) {
        this.account = account;
        this.setup = setup;
    }

    private boolean isSetup() {
        return setup != null;
    }

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.hiddenAccountsUpdated);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.hiddenAccountsUpdated);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.hiddenAccountsUpdated && !isSetup() && !HiddenAccounts.isHidden(this.account)) {
            finishFragment();
        }
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(isSetup() ? R.string.HiddenAccountOptionsTitle : R.string.HiddenAccountSettings);
    }

    // region values

    private boolean openFromLock() {
        return isSetup() ? setup.openFromLockScreen : HiddenAccounts.canOpenFromLockScreen(account);
    }

    private boolean openFromTab() {
        return isSetup() ? setup.openFromTab : HiddenAccounts.canOpenFromTab(account);
    }

    private int notifyMode() {
        return isSetup() ? setup.notifyMode : HiddenAccounts.getNotifyMode(account);
    }

    private boolean lockOnBackground() {
        return isSetup() ? setup.lockOnBackground : HiddenAccounts.lockOnBackground(account);
    }

    private int lockIdleMinutes() {
        return isSetup() ? setup.lockIdleMinutes : HiddenAccounts.getLockIdleMinutes(account);
    }

    private void setOpenFromLock(boolean value) {
        if (isSetup()) setup.openFromLockScreen = value; else HiddenAccounts.setOpenFromLockScreen(account, value);
    }

    private void setOpenFromTab(boolean value) {
        if (isSetup()) setup.openFromTab = value; else HiddenAccounts.setOpenFromTab(account, value);
    }

    private void setNotifyMode(int mode) {
        if (isSetup()) setup.notifyMode = mode; else HiddenAccounts.setNotifyMode(account, mode);
    }

    private void setLockOnBackground(boolean value) {
        if (isSetup()) setup.lockOnBackground = value; else HiddenAccounts.setLockOnBackground(account, value);
    }

    private void setLockIdleMinutes(int minutes) {
        if (isSetup()) setup.lockIdleMinutes = minutes; else HiddenAccounts.setLockIdleMinutes(account, minutes);
    }

    private static String minutesText(int minutes) {
        return minutes <= 0 ? getString(R.string.HiddenAccountLockIdleOff) : formatString(R.string.HiddenAccountMinutes, minutes);
    }

    // endregion

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (!isSetup()) {
            items.add(UItem.asButton(ID_CHANGE_CODE, R.drawable.msg_secret, getString(R.string.HiddenAccountChangeCode)));
            items.add(UItem.asShadow(null));
        }

        items.add(UItem.asHeader(getString(R.string.HiddenAccountHowToOpen)));
        items.add(UItem.asCheck(ID_OPEN_LOCK, getString(R.string.HiddenAccountOpenLockScreen)).setChecked(openFromLock()));
        items.add(UItem.asCheck(ID_OPEN_TAB, getString(R.string.HiddenAccountOpenTabHold)).setChecked(openFromTab()));
        String openInfo = getString(R.string.HiddenAccountHowToOpenInfo);
        if (SharedConfig.passcodeHash.length() == 0) {
            openInfo += "\n\n" + getString(R.string.HiddenAccountLockScreenNeedsPasscode);
        }
        items.add(UItem.asShadow(openInfo));

        final int notify = notifyMode();
        items.add(UItem.asHeader(getString(R.string.HiddenAccountNotifications)));
        items.add(UItem.asRadio2(ID_NOTIFY_GENERIC, getString(R.string.HiddenAccountNotifyGeneric), getString(R.string.HiddenAccountNotifyGenericInfo)).setChecked(notify == HiddenAccounts.NOTIFY_GENERIC));
        items.add(UItem.asRadio2(ID_NOTIFY_NORMAL, getString(R.string.HiddenAccountNotifyNormal), getString(R.string.HiddenAccountNotifyNormalInfo)).setChecked(notify == HiddenAccounts.NOTIFY_NORMAL));
        items.add(UItem.asRadio2(ID_NOTIFY_NONE, getString(R.string.HiddenAccountNotifyNone), getString(R.string.HiddenAccountNotifyNoneInfo)).setChecked(notify == HiddenAccounts.NOTIFY_NONE));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(getString(R.string.HiddenAccountAutoLock)));
        items.add(UItem.asCheck(ID_LOCK_BACKGROUND, getString(R.string.HiddenAccountLockOnBackground)).setChecked(lockOnBackground()));
        items.add(UItem.asButton(ID_LOCK_IDLE, getString(R.string.HiddenAccountLockIdle), minutesText(lockIdleMinutes())));

        if (isSetup()) {
            items.add(UItem.asShadow(getString(R.string.HiddenAccountOptionsFooter)));
            items.add(UItem.asButton(ID_LOGIN, getString(R.string.HiddenAccountLogin)).accent());
            items.add(UItem.asShadow(null));
        } else {
            items.add(UItem.asShadow(null));
            items.add(UItem.asButton(ID_MAKE_REGULAR, getString(R.string.HiddenAccountMakeRegular)).accent());
            items.add(UItem.asButton(ID_REMOVE, getString(R.string.HiddenAccountRemove)).red());
            items.add(UItem.asShadow(getString(R.string.HiddenAccountRemoveInfo)));
            if (HiddenAccounts.getUnlockedAccount() == account) {
                items.add(UItem.asButton(ID_CLOSE, getString(R.string.HiddenAccountClose)).accent());
                items.add(UItem.asShadow(null));
            }
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_OPEN_LOCK:
            case ID_OPEN_TAB: {
                final boolean lock = item.id == ID_OPEN_LOCK ? !openFromLock() : openFromLock();
                final boolean tab = item.id == ID_OPEN_TAB ? !openFromTab() : openFromTab();
                if (!lock && !tab) {
                    BulletinFactory.of(this).createErrorBulletin(getString(R.string.HiddenAccountOpenNeedOne)).show();
                    return;
                }
                setOpenFromLock(lock);
                setOpenFromTab(tab);
                break;
            }
            case ID_NOTIFY_GENERIC:
                setNotifyMode(HiddenAccounts.NOTIFY_GENERIC);
                break;
            case ID_NOTIFY_NORMAL:
                setNotifyMode(HiddenAccounts.NOTIFY_NORMAL);
                break;
            case ID_NOTIFY_NONE:
                setNotifyMode(HiddenAccounts.NOTIFY_NONE);
                break;
            case ID_LOCK_BACKGROUND:
                setLockOnBackground(!lockOnBackground());
                break;
            case ID_LOCK_IDLE: {
                final int[] values = HiddenAccounts.IDLE_LOCK_MINUTES;
                final CharSequence[] texts = new CharSequence[values.length];
                for (int i = 0; i < values.length; i++) {
                    texts[i] = minutesText(values[i]);
                }
                showDialog(new AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(getString(R.string.HiddenAccountLockIdle))
                    .setItems(texts, (dialog, which) -> {
                        setLockIdleMinutes(values[which]);
                        listView.adapter.update(true);
                    })
                    .create());
                return;
            }
            case ID_LOGIN:
                presentFragment(new LoginActivity(account).setHiddenSetup(setup), true);
                return;
            case ID_CHANGE_CODE:
                presentFragment(new HiddenAccountCodeActivity(HiddenAccountCodeActivity.MODE_CHANGE, account));
                return;
            case ID_MAKE_REGULAR:
                showDialog(new AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(getString(R.string.HiddenAccountMakeRegular))
                    .setMessage(getString(R.string.HiddenAccountMakeRegularInfo))
                    .setPositiveButton(getString(R.string.OK), (d, w) -> HiddenAccounts.makeVisible(account))
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .create());
                return;
            case ID_REMOVE: {
                final AlertDialog dialog = new AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(getString(R.string.HiddenAccountRemove))
                    .setMessage(getString(R.string.HiddenAccountRemoveInfo))
                    .setPositiveButton(getString(R.string.Delete), (d, w) -> {
                        if (UserConfig.isValidAccount(account)) {
                            MessagesController.getInstance(account).performLogout(1);
                        }
                    })
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .create();
                showDialog(dialog);
                dialog.redPositive();
                return;
            }
            case ID_CLOSE:
                HiddenAccounts.lock();
                return;
            default:
                return;
        }
        listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
