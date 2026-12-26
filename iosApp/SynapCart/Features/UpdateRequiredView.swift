import Shared
import SwiftUI

/// Replaces the whole app when the server no longer supports this version.
struct UpdateRequiredView: View {
    @Environment(\.openURL) private var openURL
    let storeURL: String?

    var body: some View {
        VStack(spacing: Synap.spaceLg) {
            Image("LogoMark").resizable().scaledToFit().frame(width: 96, height: 96).accessibilityHidden(true)
            Text(L("update_required_title")).font(.synapTitle).accessibilityAddTraits(.isHeader)
            Text(L("update_required_body")).font(.synapBody).foregroundStyle(Synap.textMuted)
            if let storeURL, let url = URL(string: storeURL) {
                Button(L("update_required_action")) { openURL(url) }.buttonStyle(PrimaryButtonStyle())
            } else {
                Text(L("update_required_no_store")).font(.synapCallout).foregroundStyle(Synap.textMuted)
            }
        }
        .multilineTextAlignment(.center)
        .padding(Synap.screenPadding)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .synapScreen()
    }
}
