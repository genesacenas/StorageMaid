package com.bainamigo.storagemaid;

import java.io.File;

/** One row in a result list: a folder, file or app the user can tick. */
public class ScanItem {
    public String title;
    public String subtitle;
    public String pkg;            // only for apps
    public File file;             // null for apps
    public long size;
    public boolean checked;
    public boolean selectable = true;
    public boolean keepRoot;      // delete the folder's contents but keep the folder

    public ScanItem(String title, String subtitle, File file) {
        this.title = title;
        this.subtitle = subtitle;
        this.file = file;
    }
}
