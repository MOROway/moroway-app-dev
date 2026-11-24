package appinventor.ai_Jonathan_Herrmann_Engel.MOROway

import android.app.Dialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.GestureDetector
import android.view.GestureDetector.SimpleOnGestureListener
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ScaleGestureDetector.SimpleOnScaleGestureListener
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.RelativeLayout
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.Insets
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import appinventor.ai_Jonathan_Herrmann_Engel.MOROway.databinding.ActivityMorowayAppBinding
import appinventor.ai_Jonathan_Herrmann_Engel.MOROway.databinding.DialogPopupBinding
import coil3.load
import coil3.request.allowHardware
import kotlin.math.abs


class HomeActivity : MOROwayActivity() {
    private lateinit var binding: ActivityMorowayAppBinding
    private var width = 0
    private var dimen = 0
    private var unsafeArea = Insets.NONE
    private var portraitPictureSettingsEditor: SharedPreferences.Editor? = null
    private var portraitPictureCurrent = 0
    private var portraitPictureBig = false
    private var portraitPictureScaleConsumed = false
    private var portraitPictureScaled = false
    private var portraitPictureBigAndZoomed = false
    private var portraitPictureLayoutParams: RelativeLayout.LayoutParams? = null
    private var portraitPictureZoom: ScaleGestureDetector? = null
    private var portraitPictureSwipe: GestureDetector? = null
    private var portraitPictureZoomOffsetX = 0f
    private var portraitPictureZoomOffsetY = 0f
    public override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMorowayAppBinding.inflate(
            layoutInflater
        )
        setContentView(binding.root)
        // Android draws the app edge-to-edge: buttons keep clear of the system bars and cutouts,
        // the background image draws under them
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            unsafeArea = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            applyUnsafeArea()
            WindowInsetsCompat.CONSUMED
        }
        val settings = getSharedPreferences("MOROwaySettings", MODE_PRIVATE)
        val settingsEditor = settings.edit()

        val height: Int
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val windowMetrics = windowManager.currentWindowMetrics
            width = windowMetrics.bounds.width()
            height = windowMetrics.bounds.height()
        } else {
            val metrics = DisplayMetrics()
            windowManager.defaultDisplay.getMetrics(metrics)
            width = metrics.widthPixels
            height = metrics.heightPixels
        }
        dimen = height / 30
        binding.animationButton.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    WebGameActivity::class.java
                )
            )
        }
        binding.moreButton.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    MenuActivity::class.java
                )
            )
        }
        if (resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
            //Image & ImageSettings
            val portraitPictureSettings = getSharedPreferences("CSpicValue", MODE_PRIVATE)
            portraitPictureSettingsEditor = portraitPictureSettings.edit()
            portraitPictureCurrent = portraitPictureSettings.getInt("CSpic", 0)
            portraitPictureBig = portraitPictureSettings.getBoolean("CSpicBigSize", true)
            portraitPictureLayoutParams = RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            val imageContext = binding.bigStylePictures!!.context
            portraitPictureZoom = ScaleGestureDetector(
                imageContext,
                ScaleListener()
            )
            portraitPictureSwipe = GestureDetector(
                imageContext,
                SwipeListener()
            )
            updateImageSettings()
            resetImage()
            setImage()

            //Buttons
            binding.imageHandlerForwards!!.setOnClickListener { nextImage() }
            binding.imageHandlerBackwards!!.setOnClickListener { prevImage() }
            val marginHandler = width / 15
            binding.imageHandlerForwards!!.setPadding(marginHandler, 0, 0, 0)
            binding.imageHandlerBackwards!!.setPadding(0, 0, marginHandler, 0)
            binding.imageHandlerForwards!!.setTextSize(TypedValue.COMPLEX_UNIT_PX, height / 17f)
            binding.imageHandlerBackwards!!.setTextSize(TypedValue.COMPLEX_UNIT_PX, height / 17f)
            val paddingButton = height / 20
            binding.animationButton.setTextSize(TypedValue.COMPLEX_UNIT_PX, height * 0.1f)
            binding.animationButton.setTextSize(
                TypedValue.COMPLEX_UNIT_PX,
                getButtonTextSize(binding.animationButton, width, height * 0.05f)
            )
            binding.moreButton.setTextSize(TypedValue.COMPLEX_UNIT_PX, height * 0.05f)
            binding.moreButton.setTextSize(
                TypedValue.COMPLEX_UNIT_PX,
                getButtonTextSize(binding.moreButton, width / 2, height * 0.025f)
            )
            binding.moreButton.setPadding(0, paddingButton, 0, paddingButton)
        } else {
            binding.homescreenbuttons!!.setOnClickListener(null)
            //Buttons
            binding.animationButton.setTextSize(TypedValue.COMPLEX_UNIT_PX, width * 0.088f)
            binding.moreButton.setTextSize(TypedValue.COMPLEX_UNIT_PX, width * 0.044f)
            binding.aboutButton!!.setOnClickListener {
                startActivity(
                    Intent(
                        this,
                        WebHelpActivity::class.java
                    )
                )
            }
            binding.aboutButton!!.setTextSize(TypedValue.COMPLEX_UNIT_PX, width * 0.044f)
            binding.animationButton.setTextSize(
                TypedValue.COMPLEX_UNIT_PX,
                getButtonTextSize(binding.animationButton, width / 2, height * 0.044f)
            )
            val smallButtonsTextSize =
                getButtonTextSize(binding.moreButton, width / 4, height * 0.022f)
                    .coerceAtMost(
                        getButtonTextSize(
                            binding.aboutButton!!,
                            width / 4,
                            height * 0.022f
                        )
                    )
                    .coerceAtMost(binding.animationButton.textSize)
            binding.moreButton.setTextSize(
                TypedValue.COMPLEX_UNIT_PX, smallButtonsTextSize
            )
            binding.aboutButton!!.setTextSize(
                TypedValue.COMPLEX_UNIT_PX, smallButtonsTextSize
            )
        }

        //Inform about new Version or Server messages
        val settingsAnimation = getSharedPreferences("MOROwayAnimSettings", MODE_PRIVATE)
        val serverMsgSettings = getSharedPreferences("MOROwayAnimServerNote", MODE_PRIVATE)
        val lastShownVersionNote = settings.getString("versionNoteName", BuildConfig.VERSION_NAME)
        val showVersionNoteAnyway = settingsAnimation.getBoolean("showVersionNoteAgain", false)
        if (serverMsgSettings.getInt(
                "id",
                0
            ) > 0 && System.currentTimeMillis() / 1000L < serverMsgSettings.getLong("validUntil", 0)
        ) {
            val versionNote = Dialog(this, R.style.versionNoteDialog)
            val versionNoteBinding = DialogPopupBinding.inflate(
                layoutInflater
            )
            versionNote.setContentView(versionNoteBinding.root)
            versionNote.setTitle(serverMsgSettings.getString("title", ""))
            versionNote.window!!
                .setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
                )
            versionNoteBinding.popupMainText.text = serverMsgSettings.getString("text", "")
            versionNoteBinding.showAgainContainer.visibility = View.VISIBLE
            versionNoteBinding.showAgainText.visibility = View.VISIBLE
            val linkToServer = serverMsgSettings.getString("link", null)
            if (!linkToServer.isNullOrEmpty()) {
                versionNoteBinding.linkbutton.visibility = View.VISIBLE
                versionNoteBinding.linkbutton.setOnClickListener {
                    val intent = Intent(Intent.ACTION_VIEW)
                    intent.data = linkToServer.toUri()
                    startActivity(intent)
                }
            }
            val imageSrc = serverMsgSettings.getString("image", null)
            if (!imageSrc.isNullOrEmpty()) {
                versionNoteBinding.versioNoteImage.load(imageSrc) { allowHardware(false) }
                versionNoteBinding.versioNoteImage.visibility = View.VISIBLE
                val imageLink = serverMsgSettings.getString("imageLink", null)
                if (!imageLink.isNullOrEmpty()) {
                    versionNoteBinding.versioNoteImage.setOnClickListener {
                        val intent = Intent(Intent.ACTION_VIEW)
                        intent.data = imageLink.toUri()
                        startActivity(intent)
                    }
                }
            }
            val imageSrcBackground = serverMsgSettings.getString("backgroundImage", null)
            if (!imageSrcBackground.isNullOrEmpty()) {
                versionNoteBinding.versioNoteBackgroundImage.load(imageSrcBackground) {
                    allowHardware(
                        false
                    )
                }
                versionNoteBinding.versioNoteBackgroundImage.visibility = View.VISIBLE
            }
            versionNoteBinding.button.setOnClickListener {
                if (!versionNoteBinding.showAgain.isChecked) {
                    serverMsgSettings.edit {
                        putInt("id", 0)
                    }
                }
                versionNote.dismiss()
            }
            versionNote.show()
        } else if (lastShownVersionNote != BuildConfig.VERSION_NAME && BuildConfig.VERSION_NAME.endsWith(
                ".0"
            ) || showVersionNoteAnyway
        ) {
            val versionNote = Dialog(this, R.style.versionNoteDialog)
            val versionNoteBinding = DialogPopupBinding.inflate(
                layoutInflater
            )
            versionNote.setContentView(versionNoteBinding.root)
            versionNote.setTitle(
                getString(
                    R.string.d_update_title,
                    getString(R.string.generalNewVersion),
                    BuildConfig.VERSION_NAME
                )
            )
            versionNote.window!!
                .setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
                )
            versionNoteBinding.popupMainText.text =
                getString(R.string.d_update_text, getString(R.string.d_update_changelog))
            versionNoteBinding.button.setOnClickListener {
                settingsEditor.putString("versionNoteName", BuildConfig.VERSION_NAME)
                settingsEditor.apply()
                settingsAnimation.edit {
                    putBoolean("showVersionNoteAgain", false)
                }
                versionNote.dismiss()
            }
            versionNote.show()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
            try {
                portraitPictureZoom!!.onTouchEvent(event)
                portraitPictureSwipe!!.onTouchEvent(event)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            // The zoom ends its gestures already when the fingers come close, a used up gesture
            // only ends when they are lifted
            if (event.actionMasked == MotionEvent.ACTION_UP
                || event.actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                portraitPictureScaleConsumed = false
                portraitPictureScaled = false
            }
        }
        return true
    }

    private fun getButtonTextSize(view: Button, maxWidth: Int, minSize: Float): Float {
        var size = view.textSize
        if (view.text.length * size > maxWidth) {
            size = maxWidth / (view.text.length).toFloat()
        }
        return size.coerceAtLeast(minSize)
    }

    private fun updateImageSettings() {
        val portraitPictureLimit = 6
        if (portraitPictureCurrent < 0) {
            portraitPictureCurrent = portraitPictureLimit - 1
        } else if (portraitPictureCurrent >= portraitPictureLimit) {
            portraitPictureCurrent = 0
        }
        portraitPictureSettingsEditor!!.putInt("CSpic", portraitPictureCurrent)
        portraitPictureSettingsEditor!!.putBoolean("CSpicBigSize", portraitPictureBig)
        portraitPictureSettingsEditor!!.apply()
    }

    private fun applyUnsafeArea() {
        if (resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
            resetImage()
        } else {
            binding.homescreenbuttons!!.setPadding(
                unsafeArea.left, unsafeArea.top, unsafeArea.right, unsafeArea.bottom
            )
            binding.appName!!.translationY = -unsafeArea.bottom.toFloat()
        }
    }

    private fun resetImage() {
        portraitPictureBigAndZoomed = false
        portraitPictureZoomOffsetX = 0f
        portraitPictureZoomOffsetY = 0f
        binding.bigStylePictures!!.scaleX = 1f
        binding.bigStylePictures!!.scaleY = 1f
        binding.bigStylePictures!!.translationX = portraitPictureZoomOffsetX
        binding.bigStylePictures!!.translationY = portraitPictureZoomOffsetY
        if (portraitPictureBig) {
            portraitPictureLayoutParams!!.removeRule(RelativeLayout.BELOW)
            binding.bigStylePictures!!.layoutParams = portraitPictureLayoutParams
            binding.bigStylePictures!!.scaleType = ImageView.ScaleType.CENTER_CROP
            binding.bigStylePictures!!.setPadding(0, 0, 0, 0)
            // The picture fills the screen under the system bars, the buttons on it keep clear
            binding.root.setPadding(0, 0, 0, 0)
            binding.animationButton.translationY = unsafeArea.top.toFloat()
            binding.ImageHandler!!.translationY = unsafeArea.top.toFloat()
            binding.ImageHandler!!.setPadding(unsafeArea.left, 0, unsafeArea.right, 0)
        } else {
            portraitPictureLayoutParams!!.addRule(RelativeLayout.BELOW, R.id.ImageHandler)
            binding.bigStylePictures!!.layoutParams = portraitPictureLayoutParams
            binding.bigStylePictures!!.scaleType = ImageView.ScaleType.FIT_CENTER
            binding.bigStylePictures!!.setPadding(0, 0, 0, 10)
            binding.root.setPadding(
                dimen + unsafeArea.left,
                dimen + unsafeArea.top,
                dimen + unsafeArea.right,
                dimen + unsafeArea.bottom
            )
            binding.animationButton.translationY = 0f
            binding.ImageHandler!!.translationY = 0f
            binding.ImageHandler!!.setPadding(0, 0, 0, 0)
        }
    }

    private fun setImage() {
        val image = when (portraitPictureCurrent) {
            5 -> R.drawable.home_portrait_5
            4 -> R.drawable.home_portrait_4
            3 -> if (portraitPictureBig) {
                R.drawable.home_portrait_3_big
            } else {
                R.drawable.home_portrait_3
            }
            2 -> if (portraitPictureBig) {
                R.drawable.home_portrait_2_big
            } else {
                R.drawable.home_portrait_2
            }
            1 -> R.drawable.home_portrait_1
            else -> if (portraitPictureBig) {
                R.drawable.home_portrait_0_big
            } else {
                R.drawable.home_portrait_0
            }
        }
        val picture = ContextCompat.getDrawable(this, image)!!
        if (portraitPictureBig) {
            binding.bigStylePictures!!.setImageDrawable(picture)
        } else {
            // A picture in its own size gets a white frame, which scales with it
            val frame = (picture.intrinsicWidth * 0.0075f).toInt()
            binding.bigStylePictures!!.setImageDrawable(
                LayerDrawable(
                    arrayOf(ColorDrawable(ContextCompat.getColor(this, R.color.white)), picture)
                ).apply {
                    setLayerInset(1, frame, frame, frame, frame)
                }
            )
        }
    }

    fun nextImage() {
        ++portraitPictureCurrent
        updateImageSettings()
        resetImage()
        setImage()
    }

    fun prevImage() {
        --portraitPictureCurrent
        updateImageSettings()
        resetImage()
        setImage()
    }

    fun setZoomOffset() {
        val xMax =
            ((binding.bigStylePictures!!.scaleX - 1) * (binding.bigStylePictures!!.width / 2))
        if (portraitPictureZoomOffsetX >= xMax) {
            portraitPictureZoomOffsetX = xMax
        } else if (portraitPictureZoomOffsetX <= -xMax) {
            portraitPictureZoomOffsetX = -xMax
        }
        val yMax =
            ((binding.bigStylePictures!!.scaleY - 1) * (binding.bigStylePictures!!.height / 2))
        if (portraitPictureZoomOffsetY >= yMax) {
            portraitPictureZoomOffsetY = yMax
        } else if (portraitPictureZoomOffsetY <= -yMax) {
            portraitPictureZoomOffsetY = -yMax
        }
        binding.bigStylePictures!!.translationX = portraitPictureZoomOffsetX
        binding.bigStylePictures!!.translationY = portraitPictureZoomOffsetY
    }

    private inner class ScaleListener : SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            portraitPictureScaled = true
            // A gesture that switched the picture size is used up until the fingers are lifted
            if (portraitPictureScaleConsumed) {
                return true
            }
            var imageScale = detector.scaleFactor
            if (imageScale > 1 && !portraitPictureBig) {
                portraitPictureBig = true
                portraitPictureScaleConsumed = true
                updateImageSettings()
                resetImage()
                setImage()
            } else if (imageScale > 0 && imageScale < 1 && binding.bigStylePictures!!.scaleX <= 1 && portraitPictureBig && !portraitPictureBigAndZoomed) {
                portraitPictureBig = false
                portraitPictureScaleConsumed = true
                updateImageSettings()
                resetImage()
                setImage()
            } else if ((imageScale > 1 || binding.bigStylePictures!!.scaleX > 1) && portraitPictureBig) {
                val imageZoomMaxScale = 3.25f
                portraitPictureBigAndZoomed = true
                val oldScale = binding.bigStylePictures!!.scaleX
                if (imageScale * binding.bigStylePictures!!.scaleX.coerceAtLeast(binding.bigStylePictures!!.scaleY) > imageZoomMaxScale
                ) {
                    imageScale =
                        imageZoomMaxScale / binding.bigStylePictures!!.scaleX.coerceAtLeast(
                            binding.bigStylePictures!!.scaleY
                        )
                }
                binding.bigStylePictures!!.scaleX =
                    1f.coerceAtLeast(imageScale * binding.bigStylePictures!!.scaleX)
                binding.bigStylePictures!!.scaleY =
                    1f.coerceAtLeast(imageScale * binding.bigStylePictures!!.scaleY)
                // Zoom at the fingers: the point between them keeps its place on the screen
                val factor = binding.bigStylePictures!!.scaleX / oldScale
                val centerX = binding.bigStylePictures!!.left + binding.bigStylePictures!!.width / 2f
                val centerY = binding.bigStylePictures!!.top + binding.bigStylePictures!!.height / 2f
                portraitPictureZoomOffsetX =
                    factor * portraitPictureZoomOffsetX + (1 - factor) * (detector.focusX - centerX)
                portraitPictureZoomOffsetY =
                    factor * portraitPictureZoomOffsetY + (1 - factor) * (detector.focusY - centerY)
                setZoomOffset()
            }
            return true
        }

        override fun onScaleEnd(detector: ScaleGestureDetector) {
            portraitPictureBigAndZoomed = false
        }
    }

    private inner class SwipeListener : SimpleOnGestureListener() {
        override fun onFling(
            e1: MotionEvent?,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            if (e1 == null) {
                return false
            }
            // Lifting the fingers after scaling is no swipe to another picture
            if (portraitPictureScaled) {
                return true
            }
            val swipeMinDistance = width / 3
            val swipeMaxOffPath = width / 5
            val swipeThresholdVelocity = 222
            if (portraitPictureBig && binding.bigStylePictures!!.scaleX > 1) {
                // A zoomed picture moves with the finger (onScroll)
                return true
            } else if (e1.x - e2.x > swipeMinDistance && abs(velocityX) > swipeThresholdVelocity && abs(
                    e1.y - e2.y
                ) < swipeMaxOffPath
            ) {
                nextImage()
            } else if (e2.x - e1.x > swipeMinDistance && abs(velocityX) > swipeThresholdVelocity && abs(
                    e1.y - e2.y
                ) < swipeMaxOffPath
            ) {
                prevImage()
            } else {
                resetImage()
            }
            return true
        }

        override fun onScroll(
            e1: MotionEvent?,
            e2: MotionEvent,
            distanceX: Float,
            distanceY: Float
        ): Boolean {
            if (!portraitPictureBig || binding.bigStylePictures!!.scaleX <= 1
                || portraitPictureZoom!!.isInProgress
            ) {
                return false
            }
            portraitPictureZoomOffsetX -= distanceX
            portraitPictureZoomOffsetY -= distanceY
            setZoomOffset()
            return true
        }

        override fun onDown(e: MotionEvent): Boolean {
            return true
        }
    }
}
