package com.bainamigo.storagemaid;

import java.util.List;

/** Shrinks large photos in place. Videos are listed as a future exercise (see docs). */
public class CompressActivity extends BaseListActivity {
    @Override protected String screenTitle() { return "Compress photos"; }
    @Override protected String intro() { return "Large photos that can be made smaller."; }
    @Override protected String actionLabel() { return "Compress"; }
    @Override protected Scanners.Result scan(Scanners.Progress p) { return Scanners.compressCandidates(this, p); }

    @Override
    protected long perform(List<ScanItem> sel, Scanners.Progress p) {
        return Scanners.compressImages(this, sel, p);
    }

    @Override
    protected String confirmText(int n, long bytes) {
        return "Compress " + n + " photo(s)? Originals are replaced only when the result is smaller.";
    }

    @Override
    protected String doneText(long freed) {
        return "Done. Saved " + Util.fmt(freed);
    }
}
