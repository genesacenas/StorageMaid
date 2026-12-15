package com.bainamigo.storagemaid;

import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import java.util.ArrayDeque;
import java.util.List;

/** Installed apps, biggest first. Tick apps to uninstall them one after another. */
public class AppsActivity extends BaseListActivity {
    private static final int REQ_UNINSTALL = 100;
    private final ArrayDeque<String> queue = new ArrayDeque<>();

    @Override protected String screenTitle() { return "Apps"; }
    @Override protected String intro() { return "Apps you installed, biggest first."; }
    @Override protected String actionLabel() { return "Uninstall"; }
    @Override protected boolean needsStorage() { return false; }
    @Override protected Scanners.Result scan(Scanners.Progress p) { return Scanners.apps(this, p); }

    @Override
    protected void onActionClicked(List<ScanItem> sel) {
        queue.clear();
        for (ScanItem it : sel) queue.add(it.pkg);
        next();
    }

    private void next() {
        String pkg = queue.poll();
        if (pkg == null) {
            rescan();
            return;
        }
        Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
        i.putExtra(Intent.EXTRA_RETURN_RESULT, true);
        startActivityForResult(i, REQ_UNINSTALL);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_UNINSTALL) next();
    }

    @Override
    protected boolean onItemLongClick(ScanItem it) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + it.pkg));
        startActivity(i);
        return true;
    }
}
