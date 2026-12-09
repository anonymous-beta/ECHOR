
package com.anonymousbeta.echor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonymousbeta.echor.network.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ECHOR_PORT = 47832

@Composable
fun ConnectionScreen(
    onOpenChat: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var addresses by remember {
        mutableStateOf(NetworkAddressProvider.getAddresses())
    }

    var listening by remember {
        mutableStateOf(EchorConnectionRepository.isListening())
    }

    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf(ECHOR_PORT.toString()) }
    var displayName by remember { mutableStateOf("") }

    var connecting by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf("Ready to establish a direct connection.")
    }

    var pendingSessions by remember {
        mutableStateOf(EchorConnectionRepository.getAllSessions().filter {
            it.state == PeerSessionState.WAITING_VERIFICATION
        })
    }

    var connectedSessions by remember {
        mutableStateOf(EchorConnectionRepository.getConnectedPeers())
    }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun refreshState() {
        addresses = NetworkAddressProvider.getAddresses()
        listening = EchorConnectionRepository.isListening()
        pendingSessions = EchorConnectionRepository.getAllSessions().filter {
            it.state == PeerSessionState.WAITING_VERIFICATION
        }
        connectedSessions = EchorConnectionRepository.getConnectedPeers()
    }

    LaunchedEffect(Unit) {
        while (true) {
            refreshState()
            delay(2500)
        }
    }

    DisposableEffect(Unit) {
        val listener = object : EchorConnectionListener {
            override fun onPendingVerification(session: PeerSession) {
                refreshState()
                status = "A peer is waiting for authentication."
            }

            override fun onPeerConnected(session: PeerSession) {
                refreshState()
                status = "${session.displayName} connected securely."
            }

            override fun onPeerDisconnected(fingerprint: String) {
                refreshState()
                status = "A peer disconnected."
            }

            override fun onMessage(message: PeerMessage) {
            }

            override fun onError(error: String) {
                errorMessage = error
                refreshState()
            }
        }

        EchorConnectionRepository.addListener(listener)

        onDispose {
            EchorConnectionRepository.removeListener(listener)
        }
    }

    fun copyAddress(value: String) {
        clipboard.setText(AnnotatedString(value))
        status = "Address copied to clipboard."
    }

    fun startServer() {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    EchorConnectionRepository.startListening(ECHOR_PORT)
                }
                refreshState()
                status = "ECHOR listener started on port $ECHOR_PORT."
                errorMessage = null
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to start listener."
            }
        }
    }

    fun stopServer() {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    EchorConnectionRepository.stopListening()
                }
                refreshState()
                status = "ECHOR listener stopped."
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to stop listener."
            }
        }
    }

    fun connectToPeer() {
        val cleanHost = host.trim()
            .removePrefix("[")
            .removeSuffix("]")

        val parsedPort = port.toIntOrNull()

        if (cleanHost.isBlank()) {
            errorMessage = "Enter the peer's IP address."
            return
        }

        if (parsedPort == null || parsedPort !in 1..65535) {
            errorMessage = "Enter a valid port between 1 and 65535."
            return
        }

        connecting = true
        errorMessage = null
        status = "Attempting direct connection..."

        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val endpoint = PeerEndpoint(
                        peerId = "manual-${cleanHost.hashCode()}-$parsedPort",
                        displayName = "New peer",
                        host = cleanHost,
                        port = parsedPort,
                        isIpv6 = cleanHost.contains(":")
                    )

                    EchorConnectionRepository.connect(endpoint)
                }

                status = "Connection attempt submitted. Waiting for peer authentication."
            } catch (e: Exception) {
                errorMessage = e.message ?: "Connection could not be started."
            } finally {
                connecting = false
                refreshState()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(
            top = 25.dp,
            bottom = 35.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    "NETWORK",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    "Your device identity and direct connections",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
        }

        item {
            ConnectionPanel {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Router,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        "ECHOR LISTENER",
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.weight(1f))
                    Surface(
                        color = if (listening)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            if (listening) "ACTIVE" else "STOPPED",
                            modifier = Modifier.padding(
                                horizontal = 10.dp,
                                vertical = 5.dp
                            ),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    "Listening port: $ECHOR_PORT",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    "Keep ECHOR open while testing direct connections. " +
                        "This screen does not yet provide a persistent background service.",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { startServer() },
                        enabled = !listening,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("START")
                    }

                    OutlinedButton(
                        onClick = { stopServer() },
                        enabled = listening,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("STOP")
                    }
                }
            }
        }

        item {
            ConnectionPanel {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Wifi,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        "MY IP ADDRESSES",
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { refreshState() }) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Refresh addresses"
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    "Share an address and port with a trusted peer.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(13.dp))

                Text(
                    "GLOBAL IPv6 CANDIDATES",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                if (addresses.globalIpv6.isEmpty()) {
                    AddressEmpty("No global IPv6 address detected.")
                } else {
                    addresses.globalIpv6.forEach { address ->
                        AddressRow(
                            address = address.address,
                            detail = address.interfaceName,
                            onCopy = { copyAddress(address.address) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    "IPv4 ADDRESSES",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                if (addresses.ipv4.isEmpty()) {
                    AddressEmpty("No IPv4 address detected.")
                } else {
                    addresses.ipv4.forEach { address ->
                        AddressRow(
                            address = address.address,
                            detail = address.interfaceName +
                                if (address.isGloballyRoutable)
                                    " · global candidate"
                                else
                                    " · local",
                            onCopy = { copyAddress(address.address) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    "PORT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                AddressRow(
                    address = ECHOR_PORT.toString(),
                    detail = "ECHOR TCP listener port",
                    onCopy = { copyAddress(ECHOR_PORT.toString()) }
                )

                Text(
                    "An address is only reachable when routing and firewall " +
                        "settings permit incoming connections. Link-local IPv6 " +
                        "addresses are not internet destinations.",
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            ConnectionPanel {
                Text(
                    "CONNECT TO A PEER",
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                Spacer(Modifier.height(7.dp))

                Text(
                    "Enter the address and port shared by the other ECHOR user.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Peer IP address") },
                    placeholder = { Text("IPv4 or IPv6 address") },
                    singleLine = true
                )

                Spacer(Modifier.height(9.dp))

                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter(Char::isDigit).take(5) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Port") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true
                )

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = { connectToPeer() },
                    enabled = !connecting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (connecting) "CONNECTING..."
                        else "CONNECT TO PEER"
                    )
                }
            }
        }

        if (pendingSessions.isNotEmpty()) {
            item {
                Text(
                    "PENDING AUTHENTICATION",
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            items(
                pendingSessions,
                key = { it.fingerprint }
            ) { session ->
                ConnectionPanel {
                    Text(
                        "Verify this peer",
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(7.dp))

                    Text(
                        "Authentication code",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        session.authenticationCode,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        "Compare this code with the other person using a separate trusted channel. Only confirm if both codes match.",
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(32) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Name for this peer") },
                        singleLine = true
                    )

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (displayName.isBlank()) {
                                errorMessage = "Enter a name for this peer."
                            } else {
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            EchorConnectionRepository.confirmPeer(
                                                session.fingerprint,
                                                session.authenticationCode,
                                                displayName.trim()
                                            )
                                        }
                                        refreshState()
                                        onOpenChat(session.fingerprint)
                                    } catch (e: Exception) {
                                        errorMessage = e.message
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.Security,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("CONFIRM MATCHING CODE")
                    }
                }
            }
        }

        if (connectedSessions.isNotEmpty()) {
            item {
                Text(
                    "CONNECTED PEERS",
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            items(
                connectedSessions,
                key = { it.fingerprint }
            ) { session ->
                ConnectionPanel {
                    Text(
                        session.displayName,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        session.fingerprint,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(9.dp))
                    Button(
                        onClick = { onOpenChat(session.fingerprint) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("OPEN CHAT")
                    }
                }
            }
        }

        item {
            Text(
                status,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (errorMessage != null) {
            item {
                Text(
                    errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun ConnectionPanel(
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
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
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun AddressRow(
    address: String,
    detail: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                address,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                detail,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(onClick = onCopy) {
            Icon(
                Icons.Default.ContentCopy,
                contentDescription = "Copy $address",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AddressEmpty(message: String) {
    Text(
        message,
        modifier = Modifier.padding(vertical = 8.dp),
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
