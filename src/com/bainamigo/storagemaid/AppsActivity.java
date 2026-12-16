package com.bainamigo.storagemaid;

import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

import java.util.ArrayDeque;
import java.util.List;

/** Installed apps, biggest first. Uninstalling needs a fingerprint approval first. */
public class AppsActivity extends BaseListActivity {
    private static final int REQ_UNINSTALL = 100;
    private final ArrayDeque<String> queue = new ArrayDeque<>();

    @Override protected String screenTitle() { return "Apps"; }
    @Override protected String intro() { return "Apps you installed, biggest first."; }
    @Override protected String actionLabel() { return "Uninstall"; }
    @Override protected boolean needsStorage() { return false; }
    @Override protected Scanners.Result scan(Scanners.Progress p) { return Scanners.apps(this, p); }

    @Override
    protected void onActionClicked(final List<ScanItem> sel) {
        if (sel.isEmpty()) {
            Toast.makeText(this, "Nothing selected", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < sel.size() && i < 3; i++) {
            if (i > 0) names.append(", ");
            names.append(sel.get(i).title);
        }
        if (sel.size() > 3) names.append(" and ").append(sel.size() - 3).append(" more");

        Biometrics.require(this, "Approve uninstall", names.toString(), new Biometrics.Callback() {
            @Override public void onApproved() {
                queue.clear();
                for (ScanItem it : sel) queue.add(it.pkg);
                next();
            }
            @Override public void onDenied(String why) {
                Toast.makeText(AppsActivity.this, "Not uninstalled: " + why, Toast.LENGTH_LONG).show();
            }
        });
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
