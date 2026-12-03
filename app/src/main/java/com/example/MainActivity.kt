package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.ui.VeinVisionViewModel
import com.example.ui.screens.Anatomy3DScreen
import com.example.ui.screens.ArCameraScreen
import com.example.ui.screens.IvTrainingScreen
import com.example.ui.screens.VrHeadsetScreen
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RagBinTheme
import com.example.ui.theme.SurgicalSurface
import com.example.ui.theme.SurgicalSurfaceElevated
import com.example.ui.theme.TextSecondary

object AppRoutes {
  const val ROUTE_AR_CAMERA = "ar_camera"
  const val ROUTE_3D_ANATOMY = "anatomy_3d"
  const val ROUTE_VR_HEADSET = "vr_headset"
  const val ROUTE_IV_TRAINING = "iv_training"
}

private data class NavTab(
  val route: String,
  val labelRes: Int,
  val icon: ImageVector?,
  val drawableRes: Int? = null,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      RagBinTheme {
        RagBinRootApp()
      }
    }
  }
}

@Composable
fun RagBinRootApp(
  viewModel: VeinVisionViewModel = viewModel(),
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: AppRoutes.ROUTE_3D_ANATOMY

  val tabs =
    listOf(
      NavTab(AppRoutes.ROUTE_AR_CAMERA, R.string.nav_ar_camera, Icons.Rounded.CameraAlt, null, "tab_ar_camera"),
      NavTab(AppRoutes.ROUTE_3D_ANATOMY, R.string.nav_3d_anatomy, Icons.Rounded.ViewInAr, null, "tab_3d_anatomy"),
      NavTab(AppRoutes.ROUTE_VR_HEADSET, R.string.nav_vr_headset, null, R.drawable.ic_vr_headset, "tab_vr_headset"),
      NavTab(AppRoutes.ROUTE_IV_TRAINING, R.string.nav_iv_training, Icons.Rounded.MedicalServices, null, "tab_iv_training"),
    )

  fun navigateToTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  val isVrFullScreen = currentRoute == AppRoutes.ROUTE_VR_HEADSET

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = ObsidianBg,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    bottomBar = {
      if (!isVrFullScreen) {
        NavigationBar(
          containerColor = SurgicalSurface,
          windowInsets = WindowInsets.navigationBars,
        ) {
          tabs.forEach { tab ->
            val selected = currentRoute == tab.route
            NavigationBarItem(
              selected = selected,
              onClick = { navigateToTab(tab.route) },
              modifier = Modifier.testTag(tab.testTag),
              icon = {
                if (tab.icon != null) {
                  Icon(
                    imageVector = tab.icon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                } else if (tab.drawableRes != null) {
                  Icon(
                    painter = painterResource(tab.drawableRes),
                    contentDescription = stringResource(tab.labelRes),
                  )
                }
              },
              label = {
                Text(
                  text = stringResource(tab.labelRes),
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                )
              },
              colors =
                NavigationBarItemDefaults.colors(
                  selectedIconColor = BiometricCyan,
                  selectedTextColor = BiometricCyan,
                  indicatorColor = SurgicalSurfaceElevated,
                  unselectedIconColor = TextSecondary,
                  unselectedTextColor = TextSecondary,
                ),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      NavHost(
        navController = navController,
        startDestination = AppRoutes.ROUTE_AR_CAMERA,
      ) {
        composable(AppRoutes.ROUTE_AR_CAMERA) {
          ArCameraScreen(
            viewModel = viewModel,
            onNavigateTo3D = { navigateToTab(AppRoutes.ROUTE_3D_ANATOMY) },
            onNavigateToVr = { navigateToTab(AppRoutes.ROUTE_VR_HEADSET) },
          )
        }
        composable(AppRoutes.ROUTE_3D_ANATOMY) {
          Anatomy3DScreen(
            viewModel = viewModel,
            onNavigateToVr = { navigateToTab(AppRoutes.ROUTE_VR_HEADSET) },
          )
        }
        composable(AppRoutes.ROUTE_VR_HEADSET) {
          BackHandler { navigateToTab(AppRoutes.ROUTE_AR_CAMERA) }
          VrHeadsetScreen(
            viewModel = viewModel,
            onExitVr = { navigateToTab(AppRoutes.ROUTE_AR_CAMERA) },
          )
        }
        composable(AppRoutes.ROUTE_IV_TRAINING) {
          IvTrainingScreen(
            viewModel = viewModel,
            onStartPracticeIn3D = { site ->
              viewModel.focusSyringeOnTargetSite(site)
              navigateToTab(AppRoutes.ROUTE_3D_ANATOMY)
            },
            onSelectVeinIn3D = { vein ->
              viewModel.selectVein(vein)
              val facingDorsal = (vein.points3D.firstOrNull()?.z ?: 0f) < 0f
              viewModel.set3DPreset(if (facingDorsal) 180f else 0f, 8f)
              navigateToTab(AppRoutes.ROUTE_3D_ANATOMY)
            },
          )
        }
      }
    }
  }
}
