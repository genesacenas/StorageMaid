package com.bainamigo.storagemaid;

/** Caches and junk screen: everything else comes from BaseListActivity. */
public class CachesActivity extends BaseListActivity {
    @Override protected String screenTitle() { return "Caches and junk"; }
    @Override protected String intro() { return "Temporary files that are safe to rebuild. Cache folders are emptied, not removed."; }
    @Override protected String actionLabel() { return "Clean"; }
    @Override protected Scanners.Result scan(Scanners.Progress p) { return Scanners.caches(this, p); }
}
