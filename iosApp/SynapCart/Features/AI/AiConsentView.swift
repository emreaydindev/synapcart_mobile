import SwiftUI

/// An open consent sheet and what to do once the user agrees.
struct AiConsentRequest: Identifiable {
    let id = UUID()
    let onGranted: @MainActor () async -> Void
}

/// Asks before any chat data goes to Google Gemini and SerpApi (App Store Guideline 5.1.2(i)).
/// Keep the text in step with the web privacy policy.
struct AiConsentView: View {
    @Environment(AppState.self) private var app
    @Environment(\.dismiss) private var dismiss
    let request: AiConsentRequest
    @State private var isSaving = false
    @State private var error: String?
    @State private var web: WebLink?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Synap.spaceLg) {
                Text(L("ai_consent_title")).font(.synapTitle).accessibilityAddTraits(.isHeader)
                Text(L("ai_consent_intro")).font(.synapBody)
                recipient("sparkles", title: "ai_consent_gemini_title", body: "ai_consent_gemini_body")
                recipient("magnifyingglass", title: "ai_consent_serp_title", body: "ai_consent_serp_body")
                Text(L("ai_consent_note")).font(.synapCallout).foregroundStyle(Synap.textMuted)
                Button(L("legal_privacy")) { web = WebLink(url: AppConfig.privacyURL) }
                    .font(.synapCallout)
                    .foregroundStyle(Synap.primary)
            }
            .padding(Synap.screenPadding)
            .padding(.top, Synap.spaceSm)
        }
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: Synap.spaceMd) {
                if let error { ErrorBanner(message: error) }
                Button(L("ai_consent_accept")) { accept() }
                    .buttonStyle(PrimaryButtonStyle(isLoading: isSaving))
                    .disabled(isSaving)
                Button(L("ai_consent_decline")) { dismiss() }
                    .buttonStyle(SecondaryButtonStyle())
            }
            .padding(Synap.screenPadding)
            .background(Synap.bg)
        }
        .synapScreen()
        .presentationDragIndicator(.visible)
        .sheet(item: $web) { SafariView(url: $0.url).ignoresSafeArea() }
    }

    private func recipient(_ icon: String, title: String, body: String) -> some View {
        HStack(alignment: .top, spacing: Synap.spaceMd) {
            Image(systemName: icon).foregroundStyle(Synap.primary).frame(width: 24).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: Synap.spaceXs) {
                Text(L(title)).font(.synapHeadline)
                Text(L(body)).font(.synapCallout).foregroundStyle(Synap.textMuted)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .synapCard()
    }

    private func accept() {
        isSaving = true
        error = nil
        Task {
            defer { isSaving = false }
            do {
                _ = try await app.client.setAiConsent(consent: true)
                dismiss()
                await request.onGranted()
            } catch {
                self.error = error.userMessage(fallback: "error_ai_consent")
            }
        }
    }
}
