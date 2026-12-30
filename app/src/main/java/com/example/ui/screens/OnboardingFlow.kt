package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.ProfileAvatarType
import com.example.data.model.ProfileCatalogs
import com.example.data.model.ProfileContentInterest
import com.example.data.model.ProfilePhotoStorage
import com.example.data.model.ProfilePresetAvatar
import com.example.data.model.VistaLanguageOption
import com.example.data.model.VistaUserProfile
import com.example.ui.components.NovaImageLoader
import com.example.ui.components.PresetAvatarBadge
import com.example.ui.components.ProfileCustomizationControls
import com.example.ui.components.ProfilePreviewCard
import com.example.ui.components.SolarIcons
import com.example.ui.components.VistaTvWordmarkLogo
import com.example.ui.theme.LocalVistaStrings
import com.example.ui.theme.PlusJakartaDisplayFamily
import com.example.ui.theme.vistaStringsFor
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class OnboardingPhase {
  SPLASH,
  WELCOME,
  STEP_LANGUAGE,
  STEP_PROFILE,
  STEP_CUSTOMIZE,
  STEP_INTERESTS,
  SETTING_UP,
}

private val DefaultPosterWallIds =
  listOf(
    "tt1375666",
    "tt0468569",
    "tt0816692",
    "tt0903747",
    "tt4574334",
    "tt15239678",
    "tt0111161",
    "tt0944947",
    "tt10919420",
    "tt1475582",
    "tt2560140",
    "tt0388629",
    "tt1190634",
    "tt5180504",
    "tt13443470",
    "tt0109830",
    "tt6751668",
    "tt2861424",
  )

private val PosterFallbackGradients =
  listOf(
    Color(0xFF1E293B) to Color(0xFF0F172A),
    Color(0xFF312E81) to Color(0xFF111827),
    Color(0xFF3F1D2B) to Color(0xFF18181B),
    Color(0xFF0F3D3E) to Color(0xFF0A0A0C),
    Color(0xFF422006) to Color(0xFF18181B),
    Color(0xFF1D4ED8) to Color(0xFF09090B),
  )

private val OnboardingCanvas = Color(0xFF0A0A0C)
private val OnboardingCardBg = Color(0xFF18181B)
private val OnboardingDivider = Color.White.copy(alpha = 0.08f)

@Composable
fun OnboardingFlow(
  initialProfile: VistaUserProfile?,
  posterUrls: List<String> = emptyList(),
  onCompleteOnboarding: (VistaUserProfile) -> Unit,
  onSkipOnboarding: () -> Unit,
  onRestoreVaultJson: suspend (String) -> Result<VistaUserProfile>,
  isAddingProfile: Boolean = false,
  onCancel: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var phase by remember(isAddingProfile) {
    mutableStateOf(if (isAddingProfile) OnboardingPhase.STEP_LANGUAGE else OnboardingPhase.SPLASH)
  }
  var profile by remember(isAddingProfile) {
    mutableStateOf(
      if (isAddingProfile) {
        VistaUserProfile(contentInterests = emptyList())
      } else {
        (initialProfile ?: VistaUserProfile()).copy(
          contentInterests = initialProfile?.contentInterests.orEmpty(),
        )
      }
    )
  }
  var languageConfirmed by remember { mutableStateOf(true) }
  var vaultError by remember { mutableStateOf<String?>(null) }
  var isRestoringVault by remember { mutableStateOf(false) }

  LaunchedEffect(isAddingProfile) {
    if (!isAddingProfile) {
      delay(1100L)
      if (phase == OnboardingPhase.SPLASH) {
        phase = OnboardingPhase.WELCOME
      }
    }
  }

  val vaultOpenLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      isRestoringVault = true
      vaultError = null
      scope.launch {
        val rawText =
          withContext(Dispatchers.IO) {
            runCatching {
              context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
          }
        if (rawText.isNullOrBlank()) {
          isRestoringVault = false
          vaultError = "Couldn't read the selected .vault file."
          return@launch
        }
        val res = onRestoreVaultJson(rawText)
        isRestoringVault = false
        res.onFailure { err ->
          vaultError = err.localizedMessage ?: "Invalid .vault backup file."
        }
      }
    }

  val stepBackHandlerEnabled =
    phase in
      listOf(
        OnboardingPhase.STEP_LANGUAGE,
        OnboardingPhase.STEP_PROFILE,
        OnboardingPhase.STEP_CUSTOMIZE,
        OnboardingPhase.STEP_INTERESTS,
      )

  BackHandler(enabled = stepBackHandlerEnabled) {
    if (phase == OnboardingPhase.STEP_LANGUAGE && isAddingProfile && onCancel != null) {
      onCancel()
    } else {
      phase =
        when (phase) {
          OnboardingPhase.STEP_LANGUAGE -> OnboardingPhase.WELCOME
          OnboardingPhase.STEP_PROFILE -> OnboardingPhase.STEP_LANGUAGE
          OnboardingPhase.STEP_CUSTOMIZE -> OnboardingPhase.STEP_PROFILE
          OnboardingPhase.STEP_INTERESTS -> OnboardingPhase.STEP_CUSTOMIZE
          else -> phase
        }
    }
  }

  val wallPosters =
    remember(posterUrls) {
      val metahub =
        DefaultPosterWallIds.map { tt ->
          "https://images.metahub.space/poster/medium/$tt/img"
        }
      (posterUrls.filter { it.isNotBlank() } + metahub).distinct().take(18)
    }

  val liveStrings = remember(profile.languageCode) { vistaStringsFor(profile.languageCode) }

  CompositionLocalProvider(LocalVistaStrings provides liveStrings) {
    Box(
      modifier =
        modifier
          .fillMaxSize()
          .background(OnboardingCanvas)
          .testTag("onboarding_root"),
    ) {
      AnimatedContent(
        targetState = phase,
        transitionSpec = {
          val isStepAdvance =
            targetState.ordinal > initialState.ordinal &&
              initialState != OnboardingPhase.SPLASH &&
              targetState != OnboardingPhase.SETTING_UP
          val isStepBack =
            targetState.ordinal < initialState.ordinal &&
              targetState != OnboardingPhase.SPLASH &&
              initialState != OnboardingPhase.SETTING_UP
          when {
            isStepAdvance ->
              (slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
              ) { it / 3 } + fadeIn(tween(240))) togetherWith
                (slideOutHorizontally(tween(220)) { -it / 5 } + fadeOut(tween(180)))
            isStepBack ->
              (slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
              ) { -it / 3 } + fadeIn(tween(240))) togetherWith
                (slideOutHorizontally(tween(220)) { it / 5 } + fadeOut(tween(180)))
            else -> fadeIn(tween(360)) togetherWith fadeOut(tween(240))
          }
        },
        label = "onboarding_phase_transition",
        modifier = Modifier.fillMaxSize(),
      ) { currentPhase ->
        when (currentPhase) {
          OnboardingPhase.SPLASH -> {
            OnboardingSplashScreen()
          }

          OnboardingPhase.WELCOME -> {
            OnboardingWelcomeScreen(
              posterUrls = wallPosters,
              isRestoringVault = isRestoringVault,
              vaultError = vaultError,
              onGetStarted = {
                vaultError = null
                phase = OnboardingPhase.STEP_LANGUAGE
              },
              onOpenVaultRestore = {
                vaultError = null
                vaultOpenLauncher.launch(arrayOf("*/*"))
              },
            )
          }

          OnboardingPhase.STEP_LANGUAGE,
          OnboardingPhase.STEP_PROFILE,
          OnboardingPhase.STEP_CUSTOMIZE,
          OnboardingPhase.STEP_INTERESTS -> {
            val stepIndex =
              when (currentPhase) {
                OnboardingPhase.STEP_LANGUAGE -> 0
                OnboardingPhase.STEP_PROFILE -> 1
                OnboardingPhase.STEP_CUSTOMIZE -> 2
                OnboardingPhase.STEP_INTERESTS -> 3
                else -> 0
              }

            val canContinue =
              when (currentPhase) {
                OnboardingPhase.STEP_LANGUAGE -> languageConfirmed && profile.languageCode.isNotBlank()
                OnboardingPhase.STEP_PROFILE ->
                  profile.name.trim().isNotEmpty() || profile.avatarType != ProfileAvatarType.INITIAL
                OnboardingPhase.STEP_CUSTOMIZE -> true
                OnboardingPhase.STEP_INTERESTS -> profile.contentInterests.isNotEmpty()
                else -> true
              }

            OnboardingStepShell(
              stepIndex = stepIndex,
              totalSteps = 4,
              canContinue = canContinue,
              onBack = {
                if (currentPhase == OnboardingPhase.STEP_LANGUAGE && isAddingProfile && onCancel != null) {
                  onCancel()
                } else {
                  phase =
                    when (currentPhase) {
                      OnboardingPhase.STEP_LANGUAGE -> OnboardingPhase.WELCOME
                      OnboardingPhase.STEP_PROFILE -> OnboardingPhase.STEP_LANGUAGE
                      OnboardingPhase.STEP_CUSTOMIZE -> OnboardingPhase.STEP_PROFILE
                      OnboardingPhase.STEP_INTERESTS -> OnboardingPhase.STEP_CUSTOMIZE
                      else -> OnboardingPhase.WELCOME
                    }
                }
              },
              onSkip = {
                if (isAddingProfile && onCancel != null) {
                  onCancel()
                } else {
                  onSkipOnboarding()
                }
              },
              onContinue = {
                phase =
                  when (currentPhase) {
                    OnboardingPhase.STEP_LANGUAGE -> OnboardingPhase.STEP_PROFILE
                    OnboardingPhase.STEP_PROFILE -> OnboardingPhase.STEP_CUSTOMIZE
                    OnboardingPhase.STEP_CUSTOMIZE -> OnboardingPhase.STEP_INTERESTS
                    OnboardingPhase.STEP_INTERESTS -> OnboardingPhase.SETTING_UP
                    else -> OnboardingPhase.SETTING_UP
                  }
              },
            ) {
              when (currentPhase) {
                OnboardingPhase.STEP_LANGUAGE -> {
                  StepChooseLanguage(
                    selectedCode = profile.languageCode,
                    onSelectLanguage = { lang ->
                      languageConfirmed = true
                      profile = profile.copy(languageCode = lang.code)
                    },
                  )
                }

                OnboardingPhase.STEP_PROFILE -> {
                  StepCreateProfile(
                    profile = profile,
                    onUpdate = { profile = it },
                  )
                }

                OnboardingPhase.STEP_CUSTOMIZE -> {
                  StepMakeItYours(
                    profile = profile,
                    onUpdate = { profile = it },
                  )
                }

                OnboardingPhase.STEP_INTERESTS -> {
                  StepWhatToWatch(
                    profile = profile,
                    onUpdate = { profile = it },
                  )
                }

                else -> Unit
              }
            }
          }

          OnboardingPhase.SETTING_UP -> {
            OnboardingSettingUpScreen(
              posterUrls = wallPosters,
              profile = profile,
              onFinished = {
                val finalized =
                  if (profile.contentInterests.isEmpty()) {
                    profile.copy(
                      contentInterests =
                        listOf(ProfileContentInterest.MOVIES, ProfileContentInterest.TV_SHOWS),
                    )
                  } else {
                    profile
                  }
                onCompleteOnboarding(finalized)
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun OnboardingSplashScreen() {
  val scale by animateFloatAsState(
    targetValue = 1f,
    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
    label = "splash_logo_scale",
  )
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(OnboardingCanvas)
        .testTag("onboarding_splash"),
    contentAlignment = Alignment.Center,
  ) {
    VistaTvWordmarkLogo(
      baseColor = Color.White,
      accentColor = Color.White,
      height = 48.dp,
      modifier = Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
      },
    )
  }
}

@Composable
private fun OnboardingWelcomeScreen(
  posterUrls: List<String>,
  isRestoringVault: Boolean,
  vaultError: String?,
  onGetStarted: () -> Unit,
  onOpenVaultRestore: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  val strings = LocalVistaStrings.current

  val greetings = remember { ProfileCatalogs.languages.map { it.greeting } }
  var greetingIdx by remember { mutableIntStateOf(0) }
  var glowTransitioning by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    while (true) {
      delay(1650L)
      greetingIdx = (greetingIdx + 1) % greetings.size
    }
  }

  val glowProgress by animateFloatAsState(
    targetValue = if (glowTransitioning) 1f else 0f,
    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
    label = "welcome_glow_wipe",
  )

  val transition = rememberInfiniteTransition(label = "welcome_poster_wall")
  val driftFraction by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = 24_000, easing = LinearEasing),
        repeatMode = RepeatMode.Reverse,
      ),
    label = "poster_drift",
  )

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(OnboardingCanvas)
        .clipToBounds()
        .testTag("onboarding_welcome"),
  ) {
    // Tilted slow-scrolling poster wall background
    Row(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            rotationZ = -13f
            scaleX = 1.32f
            scaleY = 1.32f
            translationY = -40f
          },
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      for (col in 0 until 3) {
        val columnDirection = if (col % 2 == 0) -1f else 1f
        val offsetPx = (driftFraction - 0.5f) * 190f * columnDirection
        Column(
          modifier =
            Modifier.weight(1f)
              .graphicsLayer { translationY = offsetPx },
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          for (row in 0 until 6) {
            val posterIdx = (col * 6 + row) % posterUrls.size.coerceAtLeast(1)
            val posterUrl = posterUrls.getOrNull(posterIdx)
            val gradPair = PosterFallbackGradients[(col * 3 + row) % PosterFallbackGradients.size]
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(0.68f)
                  .clip(RoundedCornerShape(18.dp))
                  .background(
                    Brush.linearGradient(listOf(gradPair.first, gradPair.second))
                  )
                  .alpha(0.60f),
            ) {
              if (!posterUrl.isNullOrBlank()) {
                AsyncImage(
                  model = posterUrl,
                  imageLoader = imageLoader,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
          }
        }
      }
    }

    // Smooth matte charcoal gradient scrim from bottom
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.0f to OnboardingCanvas.copy(alpha = 0.36f),
              0.38f to OnboardingCanvas.copy(alpha = 0.62f),
              0.68f to OnboardingCanvas.copy(alpha = 0.94f),
              1.0f to OnboardingCanvas,
            )
          ),
    )

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 24.dp, vertical = 28.dp),
      verticalArrangement = Arrangement.Bottom,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(Modifier.weight(1f))

      VistaTvWordmarkLogo(
        baseColor = Color.White,
        accentColor = Color.White,
        height = 42.dp,
      )

      Spacer(Modifier.height(14.dp))

      // Apple / RE:OTAKU multi-language animated greeting cycler (responsive auto-fit for Devanagari & all scripts)
      BoxWithConstraints(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 78.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
      ) {
        val responsiveGreetingSize =
          when {
            maxWidth < 300.dp -> 28.sp
            maxWidth < 400.dp -> 32.sp
            else -> 36.sp
          }
        AnimatedContent(
          targetState = greetings[greetingIdx],
          transitionSpec = {
            (slideInVertically(
              animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
            ) { it / 2 } + fadeIn(tween(260))) togetherWith
              (slideOutVertically(tween(220)) { -it / 2 } + fadeOut(tween(180)))
          },
          label = "welcome_greeting_cycle",
        ) { greetingText ->
          Text(
            text = greetingText,
            style =
              MaterialTheme.typography.displaySmall.copy(
                fontFamily = PlusJakartaDisplayFamily,
                fontSize = responsiveGreetingSize,
                lineHeight = (responsiveGreetingSize.value * 1.38f).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
              ),
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
          )
        }
      }

      Spacer(Modifier.height(6.dp))

      Text(
        text = strings.tagline,
        style =
          MaterialTheme.typography.titleMedium.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 22.sp,
          ),
        color = Color.White.copy(alpha = 0.76f),
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 12.dp),
      )

      Spacer(Modifier.height(32.dp))

      if (!vaultError.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFF3F1D2B),
          border = BorderStroke(1.dp, Color(0xFFE55B66).copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        ) {
          Text(
            text = vaultError,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFFCA5A5),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          )
        }
      }

      Button(
        onClick = {
          if (!glowTransitioning) {
            glowTransitioning = true
            scope.launch {
              delay(220L)
              onGetStarted()
            }
          }
        },
        enabled = !isRestoringVault && !glowTransitioning,
        shape = RoundedCornerShape(999.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = OnboardingCanvas,
          ),
        modifier =
          Modifier.fillMaxWidth()
            .height(54.dp)
            .graphicsLayer {
              val s = 1f - glowProgress * 0.03f
              scaleX = s
              scaleY = s
            }
            .testTag("onboarding_get_started_button"),
      ) {
        Text(
          text = strings.getStarted,
          style =
            MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
            ),
        )
      }

      Spacer(Modifier.height(10.dp))

      TextButton(
        onClick = onOpenVaultRestore,
        enabled = !isRestoringVault && !glowTransitioning,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .testTag("onboarding_have_account_button"),
      ) {
        if (isRestoringVault) {
          CircularProgressIndicator(
            color = Color.White,
            strokeWidth = 2.dp,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = strings.restoringVault,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = Color.White.copy(alpha = 0.85f),
          )
        } else {
          Text(
            text = strings.haveAccount,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = Color.White.copy(alpha = 0.78f),
          )
        }
      }
    }

    // Clean neutral light-bloom transition overlay (no colored tint)
    if (glowProgress > 0.01f) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  Color.White.copy(alpha = 0.16f * glowProgress),
                  Color.Transparent,
                ),
              center = Offset(size.width * 0.5f, size.height * 0.84f),
              radius = size.maxDimension * (0.35f + 0.9f * glowProgress),
            ),
          center = Offset(size.width * 0.5f, size.height * 0.84f),
          radius = size.maxDimension * (0.35f + 0.9f * glowProgress),
        )
      }
    }
  }
}

@Composable
private fun OnboardingStepShell(
  stepIndex: Int,
  totalSteps: Int,
  canContinue: Boolean,
  onBack: () -> Unit,
  onSkip: () -> Unit,
  onContinue: () -> Unit,
  content: @Composable () -> Unit,
) {
  val strings = LocalVistaStrings.current

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(OnboardingCanvas)
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding(),
  ) {
    // Top Navigation Shell
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
      IconButton(
        onClick = onBack,
        modifier =
          Modifier.align(Alignment.CenterStart)
            .testTag("onboarding_back_button"),
      ) {
        Icon(
          imageVector = SolarIcons.Linear.ArrowLeft,
          contentDescription = "Back",
          tint = Color.White,
          modifier = Modifier.size(22.dp),
        )
      }

      // Centered animated step progress dots
      Row(
        modifier = Modifier.align(Alignment.Center),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        for (i in 0 until totalSteps) {
          val isActive = i == stepIndex
          val isDone = i < stepIndex
          val dotWidth by animateDpAsState(
            targetValue = if (isActive) 22.dp else 7.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "step_dot_width",
          )
          Box(
            modifier =
              Modifier.height(7.dp)
                .width(dotWidth)
                .clip(CircleShape)
                .background(
                  when {
                    isActive -> Color.White
                    isDone -> Color.White.copy(alpha = 0.56f)
                    else -> Color.White.copy(alpha = 0.20f)
                  }
                )
          )
        }
      }

      TextButton(
        onClick = onSkip,
        modifier =
          Modifier.align(Alignment.CenterEnd)
            .minimumInteractiveComponentSize()
            .testTag("onboarding_not_now_button"),
      ) {
        Text(
          text = strings.notNow,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
          color = Color.White.copy(alpha = 0.72f),
        )
      }
    }

    // Main content
    Box(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 20.dp),
    ) {
      content()
    }

    // Pinned bottom Continue button
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.verticalGradient(
              listOf(Color.Transparent, OnboardingCanvas.copy(alpha = 0.94f), OnboardingCanvas)
            )
          )
          .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
      Button(
        onClick = onContinue,
        enabled = canContinue,
        shape = RoundedCornerShape(999.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = OnboardingCanvas,
            disabledContainerColor = Color.White.copy(alpha = 0.22f),
            disabledContentColor = Color.White.copy(alpha = 0.45f),
          ),
        modifier =
          Modifier.fillMaxWidth()
            .height(54.dp)
            .testTag("onboarding_continue_button"),
      ) {
        Text(
          text = if (stepIndex == totalSteps - 1) strings.finishCta else strings.continueCta,
          style =
            MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
            ),
        )
      }
    }
  }
}

@Composable
private fun OnboardingStepHeader(
  title: String,
  subtitle: String,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = title,
      style =
        MaterialTheme.typography.headlineMedium.copy(
          fontFamily = PlusJakartaDisplayFamily,
          fontSize = 27.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.5).sp,
        ),
      color = Color.White,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = Color(0xFFA1A1AA),
    )
  }
}

@Composable
private fun StepChooseLanguage(
  selectedCode: String,
  onSelectLanguage: (VistaLanguageOption) -> Unit,
) {
  val strings = LocalVistaStrings.current

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
  ) {
    OnboardingStepHeader(
      title = strings.chooseLanguageTitle,
      subtitle = strings.chooseLanguageSubtitle,
    )

    Surface(
      shape = RoundedCornerShape(24.dp),
      color = OnboardingCardBg,
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        ProfileCatalogs.languages.forEachIndexed { idx, lang ->
          val selected = lang.code.equals(selectedCode, ignoreCase = true)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { onSelectLanguage(lang) }
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("onboarding_language_${lang.code}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = lang.nativeName,
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = Color.White,
                )
                Text(
                  text = "· ${lang.greeting}",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFA1A1AA),
                )
              }
              Text(
                text = lang.englishName,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF71717A),
              )
            }

            if (selected) {
              Icon(
                imageVector = SolarIcons.Bold.CheckCircle,
                contentDescription = "Selected language",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          if (idx < ProfileCatalogs.languages.lastIndex) {
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 18.dp),
              thickness = 1.dp,
              color = OnboardingDivider,
            )
          }
        }
      }
    }
    Spacer(Modifier.height(16.dp))
  }
}

@Composable
private fun StepCreateProfile(
  profile: VistaUserProfile,
  onUpdate: (VistaUserProfile) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current
  val strings = LocalVistaStrings.current

  var avatarTab by remember(profile.avatarType) { mutableStateOf(profile.avatarType) }
  var isCopyingPhoto by remember { mutableStateOf(false) }

  val gifAndDocumentPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      isCopyingPhoto = true
      scope.launch {
        val saved =
          withContext(Dispatchers.IO) {
            ProfilePhotoStorage.copyPickedMediaToInternalStorage(context, uri)
          }
        isCopyingPhoto = false
        if (saved != null) {
          onUpdate(
            profile.copy(
              avatarType = ProfileAvatarType.PHOTO,
              photoPath = saved.first,
              photoBase64Thumb = saved.second,
            )
          )
        }
      }
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      isCopyingPhoto = true
      scope.launch {
        val saved =
          withContext(Dispatchers.IO) {
            ProfilePhotoStorage.copyPickedMediaToInternalStorage(context, uri)
          }
        isCopyingPhoto = false
        if (saved != null) {
          onUpdate(
            profile.copy(
              avatarType = ProfileAvatarType.PHOTO,
              photoPath = saved.first,
              photoBase64Thumb = saved.second,
            )
          )
        }
      }
    }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    OnboardingStepHeader(
      title = strings.createProfileTitle,
      subtitle = strings.createProfileSubtitle,
    )

    ProfilePreviewCard(
      profile = profile,
      subtitle = if (profile.name.isBlank()) strings.guestProfile else strings.vistaProfileSubtitle,
      showCoverGlow = false,
    )

    // Apple iOS style inline grouped row: "Name | What should we call you?"
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = OnboardingCardBg,
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = strings.nameLabel,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White,
          modifier = Modifier.width(62.dp),
        )
        BasicTextField(
          value = profile.name,
          onValueChange = { next ->
            onUpdate(profile.copy(name = next.take(28)))
          },
          singleLine = true,
          textStyle =
            TextStyle(
              fontFamily = PlusJakartaDisplayFamily,
              fontSize = 16.sp,
              fontWeight = FontWeight.Medium,
              color = Color.White,
            ),
          cursorBrush = SolidColor(Color.White),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
          decorationBox = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
              if (profile.name.isEmpty()) {
                Text(
                  text = strings.namePlaceholder,
                  style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp),
                  color = Color(0xFF71717A),
                )
              }
              innerTextField()
            }
          },
          modifier = Modifier.weight(1f).testTag("onboarding_profile_name_input"),
        )
      }
    }

    // Avatar selector card
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = OnboardingCardBg,
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(Color(0xFF101013))
              .padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf(
            ProfileAvatarType.INITIAL to strings.avatarInitial,
            ProfileAvatarType.PRESET to strings.avatarPresets,
            ProfileAvatarType.PHOTO to strings.avatarPhoto,
          ).forEach { (tab, label) ->
            val selected = avatarTab == tab
            Surface(
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(11.dp))
                  .clickable {
                    avatarTab = tab
                    if (tab == ProfileAvatarType.INITIAL || tab == ProfileAvatarType.PRESET) {
                      onUpdate(profile.copy(avatarType = tab))
                    } else if (!profile.photoPath.isNullOrBlank()) {
                      onUpdate(profile.copy(avatarType = ProfileAvatarType.PHOTO))
                    }
                  }
                  .testTag("onboarding_avatar_tab_${tab.name.lowercase()}"),
              shape = RoundedCornerShape(11.dp),
              color = if (selected) Color(0xFF27272E) else Color.Transparent,
            ) {
              Box(
                modifier = Modifier.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = if (selected) Color.White else Color(0xFFA1A1AA),
                )
              }
            }
          }
        }

        when (avatarTab) {
          ProfileAvatarType.INITIAL -> {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(ProfileCatalogs.colorSwatches, key = { it }) { hex ->
                val active = profile.accentColorHex == hex
                Box(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .size(48.dp)
                      .clip(CircleShape)
                      .clickable {
                        onUpdate(
                          profile.copy(
                            avatarType = ProfileAvatarType.INITIAL,
                            accentColorHex = hex,
                          )
                        )
                      },
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier =
                      Modifier.size(34.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .then(
                          if (active) Modifier.border(2.5.dp, Color.White, CircleShape)
                          else Modifier
                        ),
                  )
                }
              }
            }
          }

          ProfileAvatarType.PRESET -> {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              contentPadding = PaddingValues(end = 4.dp),
            ) {
              items(ProfilePresetAvatar.entries, key = { it.id }) { preset ->
                val selected =
                  profile.avatarType == ProfileAvatarType.PRESET &&
                    profile.presetAvatarId == preset.id
                Column(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(16.dp))
                      .clickable {
                        onUpdate(
                          profile.copy(
                            avatarType = ProfileAvatarType.PRESET,
                            presetAvatarId = preset.id,
                          )
                        )
                      }
                      .padding(6.dp)
                      .testTag("onboarding_preset_${preset.id}"),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(56.dp)
                        .clip(CircleShape)
                        .then(
                          if (selected) Modifier.border(2.5.dp, Color.White, CircleShape)
                          else Modifier
                        )
                        .padding(if (selected) 3.dp else 0.dp)
                        .clip(CircleShape),
                  ) {
                    PresetAvatarBadge(preset = preset, size = 56.dp)
                  }
                  Text(
                    text = preset.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color.White else Color(0xFFA1A1AA),
                  )
                }
              }
            }
          }

          ProfileAvatarType.PHOTO -> {
            val safePhoto = profile.photoPath?.takeIf { it.isNotBlank() }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Button(
                  onClick = {
                    photoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  enabled = !isCopyingPhoto,
                  shape = RoundedCornerShape(14.dp),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = Color.White,
                      contentColor = OnboardingCanvas,
                    ),
                  modifier =
                    Modifier.weight(1f)
                      .height(48.dp)
                      .testTag("onboarding_pick_photo_button"),
                ) {
                  Text(
                    text = if (isCopyingPhoto) "..." else "Photo Picker",
                    fontWeight = FontWeight.SemiBold,
                  )
                }
                OutlinedButton(
                  onClick = { gifAndDocumentPicker.launch(arrayOf("image/*")) },
                  enabled = !isCopyingPhoto,
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                  modifier =
                    Modifier.weight(1f)
                      .height(48.dp)
                      .testTag("onboarding_pick_gif_button"),
                ) {
                  Text("GIF / File", fontWeight = FontWeight.Medium)
                }
              }
              if (safePhoto != null && File(safePhoto).exists()) {
                TextButton(
                  onClick = {
                    onUpdate(
                      profile.copy(
                        avatarType = ProfileAvatarType.INITIAL,
                        photoPath = null,
                        photoBase64Thumb = null,
                      )
                    )
                  },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text("Remove photo", color = Color(0xFFE55B66))
                }
              }
            }
          }
        }
      }
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun StepMakeItYours(
  profile: VistaUserProfile,
  onUpdate: (VistaUserProfile) -> Unit,
) {
  val strings = LocalVistaStrings.current

  Column(modifier = Modifier.fillMaxSize()) {
    OnboardingStepHeader(
      title = strings.makeItYoursTitle,
      subtitle = strings.makeItYoursSubtitle,
    )

    // Pinned centered Preview Card
    ProfilePreviewCard(
      profile = profile,
      subtitle = "${profile.avatarFrame.label} · ${profile.nameEffect.label}",
    )

    Spacer(Modifier.height(16.dp))

    Column(
      modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
    ) {
      ProfileCustomizationControls(
        profile = profile,
        onUpdate = onUpdate,
      )
      Spacer(Modifier.height(20.dp))
    }
  }
}

@Composable
private fun StepWhatToWatch(
  profile: VistaUserProfile,
  onUpdate: (VistaUserProfile) -> Unit,
) {
  val strings = LocalVistaStrings.current

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    OnboardingStepHeader(
      title = strings.whatToWatchTitle,
      subtitle = strings.whatToWatchSubtitle,
    )

    // Formats 2x2 Visual Dark Cards
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = strings.formatsLabel,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
      )
      ProfileContentInterest.entries.chunked(2).forEach { pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          pair.forEach { interest ->
            val selected = interest in profile.contentInterests
            val tintPair = interestGradientColors(interest)
            Surface(
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(20.dp))
                  .clickable {
                    val updated =
                      if (selected) profile.contentInterests - interest
                      else profile.contentInterests + interest
                    onUpdate(profile.copy(contentInterests = updated))
                  }
                  .testTag("onboarding_interest_${interest.name.lowercase()}"),
              shape = RoundedCornerShape(20.dp),
              color = OnboardingCardBg,
              border =
                BorderStroke(
                  width = if (selected) 1.7.dp else 1.dp,
                  color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
                ),
            ) {
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .background(
                      Brush.linearGradient(
                        listOf(
                          tintPair.first.copy(alpha = if (selected) 0.42f else 0.18f),
                          tintPair.second.copy(alpha = if (selected) 0.55f else 0.25f),
                          OnboardingCardBg,
                        )
                      )
                    )
                    .padding(16.dp),
              ) {
                if (selected) {
                  Icon(
                    imageVector = SolarIcons.Bold.CheckCircle,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).size(20.dp),
                  )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(
                    imageVector = interestIcon(interest),
                    contentDescription = null,
                    tint = if (selected) Color.White else Color(0xFFD4D4D8),
                    modifier = Modifier.size(24.dp),
                  )
                  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = interest.label,
                      style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                      ),
                      color = Color.White,
                    )
                    Text(
                      text = interest.subtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = Color(0xFFA1A1AA),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // 2-Column Visual Genre Cards (No audio mode / sub-dub selector)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = strings.genresLabel,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
      )
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileCatalogs.genres.chunked(2).forEach { pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            pair.forEach { genre ->
              val selected = genre in profile.favoriteGenres
              val grad = genreGradientColors(genre)
              Surface(
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                      val updated =
                        if (selected) profile.favoriteGenres - genre
                        else profile.favoriteGenres + genre
                      onUpdate(profile.copy(favoriteGenres = updated))
                    }
                    .testTag("onboarding_genre_${genre.lowercase()}"),
                shape = RoundedCornerShape(18.dp),
                color = OnboardingCardBg,
                border =
                  BorderStroke(
                    width = if (selected) 1.6.dp else 1.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
                  ),
              ) {
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(74.dp)
                      .background(
                        Brush.linearGradient(
                          listOf(
                            grad.first.copy(alpha = if (selected) 0.45f else 0.22f),
                            grad.second.copy(alpha = if (selected) 0.35f else 0.14f),
                            Color(0xFF141418),
                          )
                        )
                      )
                      .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                  if (selected) {
                    Icon(
                      imageVector = SolarIcons.Bold.CheckCircle,
                      contentDescription = "Selected genre",
                      tint = Color.White,
                      modifier = Modifier.align(Alignment.TopEnd).size(18.dp),
                    )
                  }
                  Text(
                    text = genre,
                    style = MaterialTheme.typography.titleMedium.copy(
                      fontSize = 15.5.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart),
                  )
                }
              }
            }
            if (pair.size == 1) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
    }

    Spacer(Modifier.height(14.dp))
  }
}

@Composable
private fun OnboardingSettingUpScreen(
  posterUrls: List<String>,
  profile: VistaUserProfile,
  onFinished: () -> Unit,
) {
  val context = LocalContext.current
  val imageLoader = remember(context) { NovaImageLoader.get(context) }
  val strings = LocalVistaStrings.current

  val statuses =
    remember(strings.code) {
      listOf(
        strings.statusSavingProfile,
        strings.statusCuratingHome,
        strings.statusAlmostReady,
      )
    }
  var statusIndex by remember { mutableIntStateOf(0) }
  var bgIndex by remember { mutableIntStateOf(0) }

  LaunchedEffect(Unit) {
    delay(820L)
    statusIndex = 1
    bgIndex = 1
    delay(880L)
    statusIndex = 2
    bgIndex = 2
    delay(850L)
    onFinished()
  }

  val infinite = rememberInfiniteTransition(label = "setting_up_live_bg")
  val phaseAngle by infinite.animateFloat(
    initialValue = 0f,
    targetValue = (Math.PI * 2.0).toFloat(),
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = 5200, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
    label = "setting_up_phase",
  )
  val pulseScale by infinite.animateFloat(
    initialValue = 0.88f,
    targetValue = 1.15f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
    label = "setting_up_pulse",
  )

  val activeBackdrop = posterUrls.getOrNull(bgIndex % posterUrls.size.coerceAtLeast(1))

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(OnboardingCanvas)
        .testTag("onboarding_setting_up"),
    contentAlignment = Alignment.Center,
  ) {
    Crossfade(
      targetState = activeBackdrop,
      animationSpec = tween(750),
      label = "setting_up_backdrop",
      modifier = Modifier.fillMaxSize(),
    ) { url ->
      Box(modifier = Modifier.fillMaxSize()) {
        if (!url.isNullOrBlank()) {
          AsyncImage(
            model = url,
            imageLoader = imageLoader,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.22f),
          )
        }
      }
    }

    // Clean, neutral, high-contrast Matte Charcoal backdrop scrim without accent glow tint
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(
                OnboardingCanvas.copy(alpha = 0.56f),
                OnboardingCanvas.copy(alpha = 0.78f),
                OnboardingCanvas.copy(alpha = 0.94f),
              )
            )
          )
    )

    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      VistaTvWordmarkLogo(
        baseColor = Color.White,
        accentColor = Color.White,
        height = 42.dp,
      )

      Spacer(Modifier.height(6.dp))

      Text(
        text = strings.settingThingsUpTitle,
        style =
          MaterialTheme.typography.headlineSmall.copy(
            fontFamily = PlusJakartaDisplayFamily,
            fontWeight = FontWeight.Bold,
          ),
        color = Color.White,
        textAlign = TextAlign.Center,
      )

      Text(
        text = strings.settingThingsUpHoldStill,
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.76f),
        textAlign = TextAlign.Center,
      )

      AnimatedContent(
        targetState = statuses[statusIndex],
        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(220)) },
        label = "setting_up_status",
      ) { message ->
        Text(
          text = message,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White.copy(alpha = 0.92f),
          textAlign = TextAlign.Center,
        )
      }

      Spacer(Modifier.height(6.dp))

      CircularProgressIndicator(
        color = Color.White,
        trackColor = Color.White.copy(alpha = 0.16f),
        strokeWidth = 2.5.dp,
        modifier = Modifier.size(30.dp),
      )
    }
  }
}

private fun interestIcon(interest: ProfileContentInterest): ImageVector =
  when (interest) {
    ProfileContentInterest.MOVIES -> SolarIcons.Linear.ClapperboardPlay
    ProfileContentInterest.TV_SHOWS -> SolarIcons.Linear.VideoLibrary
    ProfileContentInterest.ANIME -> SolarIcons.Linear.Star
    ProfileContentInterest.LIVE_TV -> SolarIcons.Linear.Sensors
  }

private fun interestGradientColors(interest: ProfileContentInterest): Pair<Color, Color> =
  when (interest) {
    ProfileContentInterest.MOVIES -> Color(0xFF3B8EF3) to Color(0xFF1D4ED8)
    ProfileContentInterest.TV_SHOWS -> Color(0xFF8B5CF6) to Color(0xFF4F46E5)
    ProfileContentInterest.ANIME -> Color(0xFFEC4899) to Color(0xFF9333EA)
    ProfileContentInterest.LIVE_TV -> Color(0xFF10B981) to Color(0xFF0284C7)
  }

private fun genreGradientColors(genre: String): Pair<Color, Color> =
  when (genre.trim().lowercase()) {
    "action" -> Color(0xFFEA580C) to Color(0xFF9A3412)
    "comedy" -> Color(0xFFF59E0B) to Color(0xFFB45309)
    "drama" -> Color(0xFF6366F1) to Color(0xFF312E81)
    "romance" -> Color(0xFFEC4899) to Color(0xFF9D174D)
    "thriller" -> Color(0xFF0F766E) to Color(0xFF115E59)
    "sci-fi" -> Color(0xFF0284C7) to Color(0xFF1E3A8A)
    "crime" -> Color(0xFFDC2626) to Color(0xFF7F1D1D)
    "horror" -> Color(0xFF7E22CE) to Color(0xFF3B0764)
    "sports" -> Color(0xFF16A34A) to Color(0xFF14532D)
    else -> Color(0xFF3B8EF3) to Color(0xFF1E3A8A)
  }
