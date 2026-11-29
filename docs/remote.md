# GenericUI Component-Level Remote UI Guide (`:extensions:ui:remote`)

> **Root Repository**: [**GenericUI (`../README.md`)**](../README.md) | **Master Docs Index**: [**`docs/README.md`**](./README.md)  
> **Related Guides**: [Remote UI Extension Reference (`../extensions/docs/remote.md`)](../extensions/docs/remote.md) · [Fragments & Windows (`fragments-and-windows.md`)](./fragments-and-windows.md) · [DaemonGui (`../extensions/docs/daemongui.md`)](../extensions/docs/daemongui.md) · [`lib/knode` Architecture (`../lib/knode/ARCHITECTURE.md`)](../lib/knode/ARCHITECTURE.md)

**`:extensions:ui:remote`** (`com.nexustools.genericui.ext.remote`) enables **component-level remote UI projection** across all GenericUI targets over `knode:modules:net` and `knode:extensions:binarycodecs`.

> [!IMPORTANT]
> **Real Native Client Components — Zero Surface/Pixel Streaming**:
> GenericUI Remote UI **never** streams compressed screenshots, framebuffers, or pixel tiles across the network. Instead, the server (`RemoteUiServer` + `RemoteClientSession`) serializes live component tree mutations, typed `ComponentStyle` / `ComponentBootstrap` updates, and `TitleCapabilities`-aware window chrome (`TitleBar`, `MenuBar`, `Navbar`, `BottomNavigationBar`) into compact binary frames. On the client (`RemoteUiClient` + `RemoteFragment`), `RemoteClientComponentFactory` instantiates **genuine native GenericUI components** on the client's local backend (AppKit on macOS, Win32 on Windows, GTK4/KDE on Linux, Material 3 on Android, UIKit on iOS/iPadOS, VT100 on Curses, DOM on Web).

---

## 1. Architecture & Transport Matrix

```mermaid
flowchart LR
    ServerFrag["Server Fragment & Native Tree<br/>(RemoteUiServer + RemoteClientSession)"]
    Codec["knode:extensions:binarycodecs<br/>(RemoteMessageCodec + RemoteFrameCodec)"]
    Transport["knode:modules:net / ipc / ws<br/>(TCP, TLS, IPC, WebSocket, In-Memory)"]
    Client["RemoteUiClient + RemoteClientComponentFactory<br/>(Real Local Native GenericUI Widgets)"]
    HostFrag["Client FragmentHostFragment<br/>(RemoteConnectFragment -> RemoteFragment)"]

    ServerFrag <--> Codec
    Codec <--> Transport
    Transport <--> Client
    Client --> HostFrag
```

| `RemoteTransportKind` | Backing Stack (`lib/knode`) | Typical Use Case |
| :--- | :--- | :--- |
| **`TCP`** | `knode:modules:net` (`TcpSocket` / server) | LAN/SSH-tunneled headless servers, dev tools, remote workstations |
| **`TLS`** | `knode:modules:tls` (`TLS` over `net`) | Encrypted remote management with server/CA PEM verification |
| **`IPC`** | `knode:extensions:ipc` | Local cross-process daemon-to-GUI projection (Named Pipes / `AF_UNIX`) |
| **`WEBSOCKET`** | `knode:extensions:websockets` | Browser (`:web`) clients and firewall-friendly HTTP-upgraded tunnels |
| **`IN_MEMORY`** | `InMemoryRemoteTransportRegistry` | Zero-socket local loopback and deterministic `knode:jest` unit tests |

---

## 2. Companion `:remote` Submodules

Enabling `remote()` in `genericui { extensions { remote() } }` automatically wires companion `:remote` extensions for any enabled graphics or media extensions (`RemoteComponentRegistry`):
- **`:extensions:graphics:svg:remote`** (`SvgRemoteExtension`) — Syncs mutable `Svg` scene graphs & click/hover events.
- **`:extensions:graphics:canvas2d:remote`** (`Canvas2DRemoteExtension`) — Streams compact `Canvas2D` vector/draw command batches (`Canvas2DRemoteCommandEncoder`).
- **`:extensions:graphics:canvas3d:remote`** (`Canvas3DRemoteExtension`) — Syncs `Canvas3D` commands and viewport resize/events.
- **`:extensions:media:media:remote`** (`MediaRemoteExtension`) — Projects media player controls and playback state.

---

## 3. `TitleCapabilities` Chrome Relay & `FragmentHostFragment` Main-Window Handoff

1. **Client Capability Snapshot (`RemoteClientCapabilitiesSnapshot`)**: During the handshake (`RemoteHelloMessage` $\to$ `RemoteHelloAckMessage` $\to$ `RemoteCapabilitiesMessage`), the client sends its `BackendTarget`, viewport size, density scale, `supportsSystemMenuBar`, `supportsMultipleWindows`, active `supportedExtensions`, and all 26 fields of **`TitleCapabilities`**.
2. **Native Chrome Relay (`RemoteWindowChromeMessage`)**: When the server fragment sets a `TitleBar` (with leading/center/trailing components), `MenuBar`, `Navbar`, `BottomNavigationBar`, title, icon, or fullscreen state, `RemoteUiClient` reconstructs those components locally and passes them to `RemoteFragment.applyRemoteChrome(...)`. On macOS, `MenuBar` attaches natively to the global `NSApplication.mainMenu` and `TitleBar` configures `NSWindow`/`NSToolbar`; on Windows/Linux/Swing/Mobile/Curses, each backend renders its native chrome once according to `TitleCapabilities`.
3. **Seamless Main-Window Control Inside `FragmentHostFragment`**:
   - A client app can start inside a [`FragmentHostFragment`](../common/src/commonMain/kotlin/com/nexustools/genericui/component/fragment/helper/FragmentHostFragment.kt) showing [`RemoteConnectFragment`](../extensions/ui/remote/src/commonMain/kotlin/com/nexustools/genericui/ext/remote/client/RemoteConnectFragment.kt) (which lets the user select `TCP`/`TLS`/`IPC`/`WEBSOCKET`/`IN_MEMORY`, host, port, and token).
   - Once connected, `RemoteConnectFragment` pushes a **`RemoteFragment`** onto the enclosing `FragmentHostFragment` (`host.pushFragment(RemoteFragment(client = connected))`, or `setRootFragment(...)`).
   - Simply setting **`RemoteFragment`** as the hosted fragment inside a `FragmentHostFragment` that owns the main window **automatically** gives `RemoteFragment` control of the main window's title, icon, `TitleBar`, `MenuBar`, `Navbar`, `BottomNavigationBar`, and fullscreen state via standard `Fragment` lifecycle hooks (`hostingWindow`, `attachedWindow`, `setTitleBar`, `setMenuBar`, `setNavBar`, `setBottomNavigationBar`, `setFullscreen`).

---

## 4. Quick-Start Server & Client Example

```kotlin
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.MainAppFragment
import com.nexustools.genericui.component.fragment.helper.FragmentHostFragment
import com.nexustools.genericui.ext.remote.client.RemoteConnectFragment
import com.nexustools.genericui.ext.remote.protocol.RemoteTransportKind
import com.nexustools.genericui.ext.remote.server.RemoteUiServer
import com.nexustools.genericui.ext.remote.transport.RemoteConnectConfig
import com.nexustools.genericui.ext.remote.transport.RemoteServerConfig

// Server side (e.g., inside a headless daemon or CLI process):
suspend fun startRemoteUiServer(): RemoteUiServer {
    val server = RemoteUiServer(
        config = RemoteServerConfig(
            transport = RemoteTransportKind.TCP,
            host = "0.0.0.0",
            port = 9440,
            requireToken = "secret-session-token",
            serverName = "Build Node UI"
        )
    ) { _session ->
        DashboardServerFragment() // Standard GenericUI Fragment!
    }
    return server.start()
}

// Client side (inside a desktop/mobile/web/curses GenericUI app):
@MainAppFragment(label = "Remote Viewer")
class RemoteViewerMainFragment : FragmentHostFragment(appTitle = "Remote Viewer") {
    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        // RemoteConnectFragment pushes RemoteFragment on connect; hosting RemoteFragment
        // in this main-window FragmentHostFragment automatically grants main-window chrome control.
        setRootFragment(
            RemoteConnectFragment(
                initialConfig = RemoteConnectConfig(
                    transport = RemoteTransportKind.TCP,
                    host = "127.0.0.1",
                    port = 9440
                )
            )
        )
    }
}
```

See [**`:extensions:ui:remote` Reference (`../extensions/docs/remote.md`)**](../extensions/docs/remote.md) for the complete protocol message and SPI tables.
