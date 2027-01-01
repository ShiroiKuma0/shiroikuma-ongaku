package app.simple.felicity.ui.launcher

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import app.simple.felicity.R
import app.simple.felicity.activities.MainActivity
import app.simple.felicity.databinding.FragmentSetupBinding
import app.simple.felicity.decorations.utils.PermissionUtils.isPostNotificationsPermissionGranted
import app.simple.felicity.decorations.utils.PermissionUtils.isReadMediaAudioPermissionGranted
import app.simple.felicity.decorations.utils.PermissionUtils.isSAFAccessGranted
import app.simple.felicity.decorations.utils.SkDirectoryGrants
import app.simple.felicity.extensions.fragments.MediaFragment
import app.simple.felicity.repository.services.AudioDatabaseService
import app.simple.felicity.shiroikuma.dialog.SkFiles
import app.simple.felicity.shiroikuma.dialog.SkOpenDirectory
import app.simple.felicity.utils.SkFlash

/**
 * The first screen the user sees after installing the app.
 *
 * Instead of asking for the nuclear "Manage All Files" permission,
 * we now ask the user to pick a music directory using the system's
 * Storage Access Framework directory picker. Much friendlier and Play Store approved.
 *
 * @author Hamza417
 */
class Setup : MediaFragment() {

    private lateinit var binding: FragmentSetupBinding

    private val notificationPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
    ) { _ ->
        updateNotificationPermissionStatus()
    }

    private val readMediaAudioPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
    ) { _ ->
        updateReadMediaAudioPermissionStatus()
    }

    /** The music directory, chosen in the app's own file dialog, or in Android's picker without the access to all files. */
    private val directoryPicker = registerForActivityResult(SkOpenDirectory(R.string.sk_files_for_music)) { uri: Uri? ->
        if (uri != null && !SkDirectoryGrants.persist(requireContext(), uri)) {
            SkFlash.show(requireContext(), R.string.sk_music_directory_unusable)
        }
        updateSAFPermissionStatus()
    }

    /** The access to all files was asked for from here once; after that Android's picker stands in for it. */
    private var accessAsked = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding = FragmentSetupBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireHiddenMiniPlayer()

        updateNotificationPermissionStatus()
        updateSAFPermissionStatus()
        updateReadMediaAudioPermissionStatus()

        binding.grantPostNotifications.setOnClickListener {
            requestNotificationPermission()
        }

        binding.grantManageAllFiles.setOnClickListener {
            runCatching {
                // Fork: after a restore the list already names the directory this install cannot
                // read — open the picker there, so re-granting is a confirmation, not a search.
                val lost = SkDirectoryGrants.missing(requireContext()).firstOrNull()
                if (SkFiles.askable && !SkFiles.allowed && !accessAsked) {
                    accessAsked = true
                    if (SkFiles.openSettings(requireContext())) return@runCatching
                }
                directoryPicker.launch(lost?.let { SkDirectoryGrants.initialUriFor(it) })
            }.onFailure {
                Log.e(TAG, "Failed to open the directory picker", it)
                showWarning("Failed to open the directory picker: " + it.message)
            }
        }

        binding.grantReadMediaAudio.setOnClickListener {
            requestReadMediaAudioPermission()
        }

        binding.startAppNow.setOnClickListener {
            if (areRequiredPermissionsGranted()) {
                AudioDatabaseService.startScan(requireContext())
                proceedToHome()
            }
        }

        updateStartButtonState()
    }

    override fun onResume() {
        super.onResume()
        updateNotificationPermissionStatus()
        updateSAFPermissionStatus()
        updateReadMediaAudioPermissionStatus()
        updateStartButtonState()
    }

    /**
     * The app is ready to go when the user has granted notifications, directory access,
     * and read media audio (needed for the directory hierarchy to work on Android 13+).
     */
    private fun areRequiredPermissionsGranted(): Boolean {
        return isPostNotificationsPermissionGranted() && isSAFAccessGranted() && isReadMediaAudioPermissionGranted()
    }

    private fun updateStartButtonState() {
        val enabled = areRequiredPermissionsGranted()
        binding.startAppNow.isClickable = enabled
        binding.startAppNow.alpha = if (enabled) 1.0f else 0.5f
    }

    private fun proceedToHome() {
        (requireActivity() as? MainActivity)?.showHome()
    }

    private fun requestNotificationPermission() {
        if (isPostNotificationsPermissionGranted()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun requestReadMediaAudioPermission() {
        if (isReadMediaAudioPermissionGranted()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            readMediaAudioPermissionLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
        }
    }

    private fun updateReadMediaAudioPermissionStatus() {
        if (isReadMediaAudioPermissionGranted()) {
            binding.statusReadMediaAudio.setText(R.string.granted)
        } else {
            binding.statusReadMediaAudio.setText(R.string.not_granted)
        }
        updateStartButtonState()
    }

    private fun updateNotificationPermissionStatus() {
        if (isPostNotificationsPermissionGranted()) {
            binding.statusPostNotifications.setText(R.string.granted)
        } else {
            binding.statusPostNotifications.setText(R.string.not_granted)
        }
        updateStartButtonState()
    }

    private fun setGrantedFoldersText() {
        val uris = SkDirectoryGrants.heldTrees(requireContext())

        Log.d(TAG, "Readable music directories: $uris")

        val granted = if (uris.isEmpty()) {
            getString(R.string.no_folders_granted)
        } else {
            buildString {
                uris.forEach { uri ->
                    if (isNotEmpty()) {
                        append("\n")
                    }

                    append("• ")
                    append(DocumentFile.fromTreeUri(requireContext(), uri)?.name ?: "Unknown")
                }
            }
        }

        // Fork (白い熊, 2026-09-10): the directories the list remembers but this installation cannot
        // read — a restored or reinstalled copy always starts out this way. Named here so the
        // screen says which directory to pick, and the button above opens the picker there.
        val lost = SkDirectoryGrants.missing(requireContext())
        binding.folders.text = if (lost.isEmpty()) {
            granted
        } else {
            buildString {
                append(granted)
                append("\n\n")
                append(getString(R.string.sk_grant_lost_heading))
                lost.forEach { append("\n• ").append(SkDirectoryGrants.displayPathOf(it)) }
            }
        }
    }

    private fun updateSAFPermissionStatus() {
        val granted = isSAFAccessGranted()
        if (granted) {
            binding.statusManageAllFiles.setText(R.string.granted)
        } else {
            binding.statusManageAllFiles.setText(R.string.not_granted)
        }

        updateStartButtonState()
        setGrantedFoldersText()
    }

    override val wantsMiniPlayerVisible: Boolean
        get() = false

    companion object {
        fun newInstance(): Setup {
            val args = Bundle()
            val fragment = Setup()
            fragment.arguments = args
            return fragment
        }

        const val TAG = "Setup"
    }
}