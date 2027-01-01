package app.simple.felicity.application;

import android.app.Application;
import android.content.SharedPreferences;

import app.simple.felicity.shared.shiroikuma.SkDiag;
import app.simple.felicity.shiroikuma.SkBackup;
import app.simple.felicity.shiroikuma.SkLanguage;
import app.simple.felicity.shiroikuma.dialog.SkFileAccess;
import dagger.hilt.android.HiltAndroidApp;

/**
 * The entry point for the whole app. Kicks off any one-time startup work
 * before any Activity or Service gets a chance to run.
 *
 * @author Hamza417
 */
@HiltAndroidApp
public class FelicityApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // Fork (白い熊, 2026-11-12): initialize the app-wide preference singleton here, in
        // every process, before any component of that process runs. It used to be initialized
        // only in BaseActivity.attachBaseContext, so a process whose first component was a
        // service died inside that service's constructor: FelicityPlayerService builds
        // AudioProcessorManager as a field, which builds VisualizerProcessor, whose first
        // initializer reads AudioPreferences.getFftResolution() — and getSharedPreferences()
        // throws when nothing has initialized it yet. Android Auto binds the MediaLibraryService
        // with no Activity in sight, so every car connection killed the app before
        // Service.onCreate was ever reached, and a Bluetooth media button on a cold process does
        // the same. Only the plain preferences are initialized here: the encrypted ones cost a
        // keystore round-trip and are read solely from the Activity path, which keeps
        // initializing them in attachBaseContext.
        app.simple.felicity.manager.SharedPreferences.INSTANCE.init(this);
        // Fork (白い熊 音楽 UI): upstream gives the chosen app language to Activities only;
        // services, notifications, the widget and receivers read the application's resources.
        SkLanguage.applyToApp(this);
        resetAudioDatabaseForSAFMigration();
        // Fork (白い熊, 2026-11-10): loads the diagnostics switches, renames any *.log files
        // an older build left behind, and applies the keep-for-N-days window.
        SkDiag.INSTANCE.init(this);
        // Fork (白い熊, 2026-09-10): favourites and playlists a restore could not attach yet
        // (the library was empty at the time) are attached at the end of every scan.
        SkBackup.installScanHook(this);
        // Fork (白い熊 音楽): asks at a start by hand for the access to all files, as long as it is missing.
        SkFileAccess.install(this);
    }
    
    @Override
    public void onConfigurationChanged(@androidx.annotation.NonNull android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Fork (白い熊 音楽 UI): a configuration change resets the application's locale.
        SkLanguage.applyToApp(this);
    }
    
    /**
     * One-time database wipe required for the Storage Access Framework migration.
     * <p>
     * Before SAF, the library stored plain POSIX file paths like
     * "/storage/emulated/0/Music/song.mp3". After SAF, every path is a
     * content:// URI like "content://com.android.externalstorage...". The two
     * formats are completely incompatible, so an old database would just show
     * the user a library full of missing tracks on every launch — not great.
     * <p>
     * We solve this by deleting the whole database once, right here on first
     * launch of the new build. The scanner will repopulate everything using
     * the SAF URIs the user has already granted. After this one-time wipe the
     * flag is set and the database is never touched here again.
     */
    private void resetAudioDatabaseForSAFMigration() {
        SharedPreferences prefs = getSharedPreferences("migration_flags", MODE_PRIVATE);
        boolean alreadyReset = prefs.getBoolean("saf_db_reset_v1", false);
        
        if (!alreadyReset) {
            deleteDatabase("audio.db");
            prefs.edit().putBoolean("saf_db_reset_v1", true).apply();
        }
    }
}
