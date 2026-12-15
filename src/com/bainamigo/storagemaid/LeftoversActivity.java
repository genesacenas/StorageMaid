package com.bainamigo.storagemaid;

/** Leftovers screen: everything else comes from BaseListActivity. */
public class LeftoversActivity extends BaseListActivity {
    @Override protected String screenTitle() { return "Leftovers"; }
    @Override protected String intro() { return "Folders left behind by apps you have uninstalled."; }
    @Override protected String actionLabel() { return "Delete"; }
    @Override protected Scanners.Result scan(Scanners.Progress p) { return Scanners.leftovers(this, p); }
}
