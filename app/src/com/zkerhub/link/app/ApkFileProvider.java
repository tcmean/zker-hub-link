package com.zkerhub.link.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/**
 * Zero-dependency read-only {@link ContentProvider} that exposes strictly the single SHA-256-verified
 * {@code <cacheDir>/update/update.apk} file to Android's package installer via
 * {@code content://com.zkerhub.link.update/update.apk}. Declared {@code android:exported="false"} with
 * {@code android:grantUriPermissions="true"}.
 */
public final class ApkFileProvider extends ContentProvider {
    static final String AUTHORITY = "com.zkerhub.link.update";
    static final String CONTENT_URI = "content://" + AUTHORITY + "/" + AppUpdater.UPDATE_APK;
    static final String MIME_APK = "application/vnd.android.package-archive";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return validUri(uri) ? MIME_APK : null;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) {
            throw new SecurityException("Read-only provider");
        }
        if (!validUri(uri)) {
            throw new FileNotFoundException("Unknown path");
        }
        Context ctx = getContext();
        if (ctx == null) {
            throw new FileNotFoundException("No context");
        }
        File apk = new File(new File(ctx.getCacheDir(), AppUpdater.UPDATE_DIR), AppUpdater.UPDATE_APK);
        if (!apk.isFile() || apk.length() <= 0) {
            throw new FileNotFoundException("Update APK not found");
        }
        return ParcelFileDescriptor.open(apk, Theme.APK_READ_ONLY_MODE);
    }

    static boolean validPath(String path) {
        return ("/" + AppUpdater.UPDATE_APK).equals(path);
    }

    private static boolean validUri(Uri uri) {
        return uri != null && AUTHORITY.equals(uri.getAuthority()) && validPath(uri.getPath());
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only");
    }
}
