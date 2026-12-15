package com.bainamigo.storagemaid;

/** Storage analyzer screen: everything else comes from BaseListActivity. */
public class AnalyzerActivity extends BaseListActivity {
    @Override protected String screenTitle() { return "Storage analyzer"; }
    @Override protected String intro() { return "Where your space goes. Tick any big file you want to delete."; }
    @Override protected String actionLabel() { return "Delete"; }
    @Override protected Scanners.Result scan(Scanners.Progress p) { return Scanners.analyze(this, p); }
}
