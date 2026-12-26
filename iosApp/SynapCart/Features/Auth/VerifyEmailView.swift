import Shared
import SwiftUI

/// An open "verify your email" sheet and what to do once the address is verified.
struct VerifyEmailRequest: Identifiable {
    let id = UUID()
    let onVerified: @MainActor () async -> Void
}

/// Shown before the first message of an account whose email isn't verified yet (403 `email_unverified`).
struct VerifyEmailView: View {
    @Environment(AppState.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    let request: VerifyEmailRequest
    @State private var email: String?
    @State private var isChecking = false
    @State private var isSending = false
    @State private var sent = false
    @State private var error: String?

    var body: some View {
        ScrollView {
            VStack(spacing: Synap.spaceLg) {
                Image(systemName: "envelope.badge").font(.largeTitle).foregroundStyle(Synap.primary).accessibilityHidden(true)
                Text(L("verify_email_title")).font(.synapTitle).accessibilityAddTraits(.isHeader)
                Text(email.map { L("verify_email_body", $0) } ?? L("verify_email_body_short")).font(.synapBody)
                if sent { Text(L("verify_email_sent")).font(.synapCallout).foregroundStyle(Synap.primary) }
            }
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
            .padding(Synap.screenPadding)
            .padding(.top, Synap.spaceLg)
        }
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: Synap.spaceMd) {
                if let error { ErrorBanner(message: error) }
                Button(L("verify_email_done")) { Task { await check(silent: false) } }
                    .buttonStyle(PrimaryButtonStyle(isLoading: isChecking))
                    .disabled(isChecking)
                Button(L("verify_email_resend")) { Task { await resend() } }
                    .buttonStyle(SecondaryButtonStyle())
                    .disabled(isSending)
                Button(L("ai_consent_decline")) { dismiss() }
                    .font(.synapCallout)
                    .foregroundStyle(Synap.textMuted)
                    .padding(.vertical, Synap.spaceSm)
            }
            .padding(Synap.screenPadding)
            .background(Synap.bg)
        }
        .synapScreen()
        .presentationDragIndicator(.visible)
        .task { await check(silent: true) }
        // Back from the email: continue without another tap.
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { Task { await check(silent: true) } }
        }
    }

    /// `silent`: when the sheet opens or the app returns, "not yet" isn't an error.
    private func check(silent: Bool) async {
        guard !isChecking else { return }
        isChecking = true
        defer { isChecking = false }
        if !silent { error = nil }
        do {
            let profile = try await app.client.profile()
            email = profile.email
            if profile.needsEmailVerification?.boolValue != true {
                dismiss()
                await request.onVerified()
            } else if !silent {
                sent = false
                error = L("verify_email_not_yet")
            }
        } catch {
            if !silent { self.error = error.userMessage() }
        }
    }

    private func resend() async {
        isSending = true
        defer { isSending = false }
        error = nil
        sent = false
        do {
            _ = try await app.client.resendVerificationEmail()
            sent = true
        } catch {
            self.error = error.userMessage()
        }
    }
}
