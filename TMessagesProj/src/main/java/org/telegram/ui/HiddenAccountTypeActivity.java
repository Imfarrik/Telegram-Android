package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.R;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** First step of adding an account: choose whether it is a regular or a hidden one. */
public class HiddenAccountTypeActivity extends UniversalFragment {

    private static final int ID_REGULAR = 1;
    private static final int ID_HIDDEN = 2;
    private static final int ID_CONTINUE = 3;

    private final int account;
    private boolean hidden;

    /** @param account the free account slot to log into */
    public HiddenAccountTypeActivity(int account) {
        this.account = account;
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
        return getString(R.string.HiddenAccountNewTitle);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.HiddenAccountTypeInfo)));
        items.add(UItem.asRadio2(ID_REGULAR, getString(R.string.HiddenAccountTypeRegular), getString(R.string.HiddenAccountTypeRegularInfo)).setChecked(!hidden));
        items.add(UItem.asRadio2(ID_HIDDEN, getString(R.string.HiddenAccountTypeHidden), getString(R.string.HiddenAccountTypeHiddenInfo)).setChecked(hidden));
        items.add(UItem.asShadow(hidden ? getString(R.string.HiddenAccountTypeHiddenDetails) + "\n\n" + getString(R.string.HiddenAccountTypeFooter) : null));
        items.add(UItem.asButton(ID_CONTINUE, getString(R.string.HiddenAccountContinue)).accent());
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_REGULAR || item.id == ID_HIDDEN) {
            hidden = item.id == ID_HIDDEN;
            listView.adapter.update(true);
        } else if (item.id == ID_CONTINUE) {
            if (hidden) {
                presentFragment(new HiddenAccountCodeActivity(HiddenAccountCodeActivity.MODE_SETUP, account), true);
            } else {
                presentFragment(new LoginActivity(account), true);
            }
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
