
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*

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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                val currentRoute =
                    navController.currentBackStackEntryAsState()
                        .value?.destination?.route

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
                                destination.icon,
                                contentDescription = destination.title
                            )
                        },
                        label = {
                            Text(
                                destination.title,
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
                PeersScreen()
            }

            composable("chats") {
                ChatsScreen()
            }

            composable("transfers") {
                TransfersScreen()
            }

            composable("settings") {
                SettingsScreen(
                    onAbout = {
                        navController.navigate("about")
                    }
                )
            }

            composable("about") {
                AboutScreen()
            }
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
            title,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(5.dp))

        Text(
            subtitle,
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
                        "ECHOR",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.sp
                    )

                    Text(
                        "DIRECT COMMUNICATION",
                        fontSize = 9.sp,
                        letterSpacing = 2.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Icon(
                    Icons.Default.Shield,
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
                        "NETWORK NOT INITIALIZED",
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(15.dp))

                Text(
                    "Your device",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    "ECHOR NODE",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(7.dp))

                Text(
                    "The direct connection engine will be activated " +
                        "during network integration.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )
            }
        }

        item {
            Text(
                "OVERVIEW",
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
                    "COMMUNICATION STATUS",
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(15.dp))

                InfoRow("Peer discovery", "Not initialized")
                InfoRow("Secure transport", "Not initialized")
                InfoRow("File transfer", "Not initialized")
                InfoRow("Encryption identity", "Pending setup")
            }
        }

        item {
            Text(
                "ECHOR · YOUR DEVICE, YOUR CONNECTION",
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
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )

        Spacer(Modifier.height(12.dp))

        Text(
            value,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            label,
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
            label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            value,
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
                icon,
                contentDescription = null,
                modifier = Modifier.size(43.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(18.dp))

            Text(
                title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                description,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PeersScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 27.dp)
    ) {
        ScreenHeader(
            "Peers",
            "Manage your direct communication connections"
        )

        Panel {
            Text(
                "PEER DIRECTORY",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "Your peer directory will contain multiple " +
                    "independently authenticated devices.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 19.sp
            )
        }

        EmptyState(
            Icons.Default.Devices,
            "No peers yet",
            "Your saved devices will appear here after " +
                "the connection and identity modules are integrated."
        )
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
            "Messages",
            "Your private conversations"
        )

        EmptyState(
            Icons.Default.ChatBubbleOutline,
            "No conversations",
            "Conversations will appear here when you establish " +
                "authenticated peer connections."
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
            "Transfers",
            "Direct device-to-device file exchange"
        )

        EmptyState(
            Icons.Default.FolderOpen,
            "No transfers",
            "Incoming and outgoing file transfers will appear here."
        )
    }
}

@Composable
private fun SettingsScreen(
    onAbout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 27.dp)
    ) {
        ScreenHeader(
            "Settings",
            "Configure your ECHOR experience"
        )

        Panel {
            Text(
                "APPEARANCE",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "Personalize the application and conversation colors.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(15.dp))

            Button(
                onClick = onAbout,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("ABOUT ECHOR")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Default.ArrowForward, null)
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "PREFERENCES",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        PreferenceItem(
            Icons.Default.Palette,
            "Chat appearance",
            "Choose your conversation theme"
        ) {
            onAbout()
        }

        PreferenceItem(
            Icons.Default.Security,
            "Security",
            "Identity and encryption configuration"
        ) {}

        PreferenceItem(
            Icons.Default.Storage,
            "Local storage",
            "Conversation and file storage"
        ) {}

        PreferenceItem(
            Icons.Default.Info,
            "About ECHOR",
            "Project information and creator"
        ) {
            onAbout()
        }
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
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(23.dp)
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                description,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AboutScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp)
    ) {
        ScreenHeader(
            "About ECHOR",
            "The idea behind the connection"
        )

        Panel {
            Text(
                "ECHOR",
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(7.dp))

            Text(
                "Communication without a middleman.",
                fontSize = 13.sp
            )

            Spacer(Modifier.height(19.dp))

            Text(
                "THE STORY",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(10.dp))

            Text(
                "ECHOR began with a simple question: what if two " +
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
                "CREATED BY",
                fontSize = 10.sp,
                letterSpacing = 1.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "Anonymous-beta",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(7.dp))

            Text(
                "Independent software project",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(19.dp))

            Text(
                "ECHOR · VERSION 1.0.0",
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
