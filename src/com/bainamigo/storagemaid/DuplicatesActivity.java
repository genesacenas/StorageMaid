package com.bainamigo.storagemaid;

/** Duplicate files screen: everything else comes from BaseListActivity. */
public class DuplicatesActivity extends BaseListActivity {
    @Override protected String screenTitle() { return "Duplicate files"; }
    @Override protected String intro() { return "Files with identical content, found by size and then by SHA-256 hash."; }
    @Override protected String actionLabel() { return "Delete"; }
    @Override protected Scanners.Result scan(Scanners.Progress p) { return Scanners.duplicates(this, p); }
}
