
package com.anonymousbeta.echor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.anonymousbeta.echor.ui.chat.echorChatDestination
import com.anonymousbeta.echor.ui.chat.openEchorChat

private data class Destination(
    val route: String,
    val title: String,
    val icon: ImageVector
)

private val destinations = listOf(
    Destination("home", "Home", Icons.Default.Home),
    Destination("peers", "Peers", Icons.Default.People),
    Destination("chats", "Chats", Icons.Default.ChatBubbleOutline),
    Destination("transfers", "Transfers", Icons.Default.SwapHoriz),
    Destination("settings", "Settings", Icons.Default.Settings)
)

@Composable
fun EchorApp() {
    val navController = rememberNavController()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val secondaryRoutes = setOf(
        "about",
        "appearance",
        "chat/{fingerprint}"
    )

    val showBottomBar = currentRoute !in secondaryRoutes

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    destinations.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(
                                        navController.graph.findStartDestination().id
                                    ) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.title
                                )
                            },
                            label = {
                                Text(
                                    text = destination.title,
                                    fontSize = 10.sp
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor =
                                    MaterialTheme.colorScheme.primary,
                                selectedTextColor =
                                    MaterialTheme.colorScheme.primary,
                                indicatorColor =
                                    MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->

        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {

            composable("home") {
                HomeScreen()
            }

            composable("peers") {
                ConnectionScreen(
                    onOpenChat = { fingerprint ->
                        openEchorChat(
                            navController = navController,
                            fingerprint = fingerprint
                        )
                    }
                )
            }

            composable("chats") {
                ChatsScreen()
            }

            composable("transfers") {
                TransfersScreen()
            }

            composable("settings") {
                SettingsScreen(
                    onAppearance = {
                        navController.navigate("appearance")
                    },
                    onAbout = {
                        navController.navigate("about")
                    }
                )
            }

            composable("appearance") {
                ThemeScreen()
            }

            composable("about") {
                AboutScreen()
            }

            echorChatDestination(
                navController = navController,
                peerNameProvider = { fingerprint ->
                    "Peer ${fingerprint.take(8)}"
                }
            )
        }
    }
}

@Composable
private fun ScreenHeader(
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 22.dp)
    ) {
        Text(
            text = title,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(5.dp))

        Text(
            text = subtitle,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Panel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface,
                RoundedCornerShape(18.dp)
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(18.dp)
            )
            .padding(17.dp),
        content = content
    )
}

@Composable
private fun StatusDot(
    color: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .background(color, CircleShape)
    )
}

@Composable
private fun HomeScreen() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(
            top = 27.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "ECHOR",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.sp
                    )

                    Text(
                        text = "DIRECT COMMUNICATION",
                        fontSize = 9.sp,
                        letterSpacing = 2.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(29.dp)
                )
            }
        }

        item {
            Panel {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusDot(
                        MaterialTheme.colorScheme.error
                    )

                    Spacer(Modifier.width(9.dp))

                    Text(
                        text = "NETWORK STATUS",
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(15.dp))

                Text(
                    text = "Your device",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    text = "ECHOR NODE",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(7.dp))

                Text(
                    text = "Your device acts as an independent communication endpoint. " +
                        "Direct connections become available when the network " +
                        "and peer authentication are configured.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )
            }
        }

        item {
            Text(
                text = "OVERVIEW",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                OverviewCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.People,
                    label = "PEERS",
                    value = "0"
                )

                OverviewCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Chat,
                    label = "CHATS",
                    value = "0"
                )
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                OverviewCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Upload,
                    label = "SENT",
                    value = "0"
                )

                OverviewCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Download,
                    label = "RECEIVED",
                    value = "0"
                )
            }
        }

        item {
            Panel {
                Text(
                    text = "COMMUNICATION STATUS",
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(15.dp))

                InfoRow("Peer discovery", "Not connected")
                InfoRow("Secure transport", "Not verified")
                InfoRow("File transfer", "Not connected")
                InfoRow("Encryption identity", "Setup pending")
            }
        }

        item {
            Text(
                text = "ECHOR · YOUR DEVICE, YOUR CONNECTION",
                fontSize = 9.sp,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OverviewCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String
) {
    Panel(modifier) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = value,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = label,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 80.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(43.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = description,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChatsScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 27.dp)
    ) {
        ScreenHeader(
            title = "Messages",
            subtitle = "Your private conversations"
        )

        EmptyState(
            icon = Icons.Default.ChatBubbleOutline,
            title = "No conversations",
            description = "Your conversations will appear here after " +
                "you establish authenticated peer connections."
        )
    }
}

@Composable
private fun TransfersScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 27.dp)
    ) {
        ScreenHeader(
            title = "Transfers",
            subtitle = "Direct device-to-device file exchange"
        )

        EmptyState(
            icon = Icons.Default.FolderOpen,
            title = "No transfers",
            description = "Incoming and outgoing file transfers " +
                "will appear here."
        )
    }
}

@Composable
private fun SettingsScreen(
    onAppearance: () -> Unit,
    onAbout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 27.dp)
    ) {
        ScreenHeader(
            title = "Settings",
            subtitle = "Configure your ECHOR experience"
        )

        Panel {
            Text(
                text = "PERSONALIZATION",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Adjust the appearance of ECHOR and your conversations.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(15.dp))

            Button(
                onClick = onAppearance,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null
                )

                Spacer(Modifier.width(8.dp))

                Text("CUSTOMIZE APPEARANCE")
            }
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = "PREFERENCES",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        PreferenceItem(
            icon = Icons.Default.Palette,
            title = "Chat appearance",
            description = "Choose your conversation theme",
            onClick = onAppearance
        )

        PreferenceItem(
            icon = Icons.Default.Security,
            title = "Security",
            description = "Identity and encryption configuration",
            onClick = {}
        )

        PreferenceItem(
            icon = Icons.Default.Storage,
            title = "Local storage",
            description = "Conversation and file storage",
            onClick = {}
        )

        PreferenceItem(
            icon = Icons.Default.Info,
            title = "About ECHOR",
            description = "Project information and creator",
            onClick = onAbout
        )
    }
}

@Composable
private fun PreferenceItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(23.dp)
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = description,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AboutScreen() {
    val uriHandler = LocalUriHandler.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        contentPadding = PaddingValues(
            top = 27.dp,
            bottom = 30.dp
        )
    ) {
        item {
            ScreenHeader(
                title = "About ECHOR",
                subtitle = "The idea behind the connection"
            )
        }

        item {
            Panel {
                Text(
                    text = "ECHOR",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(7.dp))

                Text(
                    text = "Communication without a middleman.",
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(19.dp))

                Text(
                    text = "THE STORY",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "ECHOR began with a simple question: what if two " +
                        "people could communicate directly, without " +
                        "depending on a central messaging service?\n\n" +
                        "We imagined an application where every device " +
                        "could become its own communication endpoint. " +
                        "Where identities belonged to their owners, " +
                        "conversations remained local, and files moved " +
                        "directly between the people exchanging them.\n\n" +
                        "That idea became ECHOR: an independent attempt " +
                        "to make direct, private communication practical.",
                    fontSize = 13.sp,
                    lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(24.dp))

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "CREATED BY",
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Anonymous-beta",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(19.dp))

                Text(
                    text = "BUILT BY",
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Anonymous-beta",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    text = "github.com/anonymous-beta",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable {
                        uriHandler.openUri("https://github.com/anonymous-beta")
                    }
                )

                Spacer(Modifier.height(20.dp))

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "SPONSORED BY",
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "CARIS_GL",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "ECHOR · VERSION 1.0.0",
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
