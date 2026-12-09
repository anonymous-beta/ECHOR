
package com.anonymousbeta.echor.ui.chat

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument

fun NavGraphBuilder.echorChatDestination(
    navController: NavController,
    peerNameProvider: (String) -> String
) {

    composable(
        route = "chat/{fingerprint}",
        arguments = listOf(
            navArgument("fingerprint") {
                type = NavType.StringType
            }
        )
    ) { entry ->

        val fingerprint = entry.arguments
            ?.getString("fingerprint")
            ?: return@composable

        ChatScreen(
            fingerprint = fingerprint,
            peerName = peerNameProvider(fingerprint),
            onBack = {
                navController.popBackStack()
            }
        )
    }
}

fun openEchorChat(
    navController: NavController,
    fingerprint: String
) {

    require(fingerprint.matches(Regex("^[a-fA-F0-9]{64}$")))

    navController.navigate("chat/$fingerprint")
}
