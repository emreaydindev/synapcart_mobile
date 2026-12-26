import Shared
import SwiftUI

/// "Report this answer" under every AI answer, with its form.
struct ReportAnswerButton: View {
    let answer: String
    /// `AnswerReportRequest.SOURCE_CHAT` or `SOURCE_COMPARE`.
    let source: String
    @State private var isOpen = false

    var body: some View {
        Button { isOpen = true } label: {
            Label(L("report_action"), systemImage: "flag")
                .font(.synapFootnote)
                .foregroundStyle(Synap.textMuted)
                .frame(minHeight: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .sheet(isPresented: $isOpen) { ReportAnswerSheet(answer: answer, source: source) }
    }
}

private struct ReportAnswerSheet: View {
    @Environment(AppState.self) private var app
    @Environment(\.dismiss) private var dismiss
    let answer: String
    let source: String
    @State private var reason: String?
    @State private var comment = ""
    @State private var isSending = false
    @State private var error: String?

    private static let reasons = ["offensive", "wrong", "unsafe", "other"]
    private static let maxComment = 500

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    ForEach(Self.reasons, id: \.self) { value in
                        Button { reason = value } label: {
                            HStack {
                                Text(L("report_reason_\(value)")).foregroundStyle(Synap.text)
                                Spacer()
                                if reason == value { Image(systemName: "checkmark").foregroundStyle(Synap.primary) }
                            }
                        }
                        .accessibilityAddTraits(reason == value ? .isSelected : [])
                    }
                } header: {
                    Text(L("report_message")).font(.synapCallout).textCase(nil)
                }
                Section {
                    TextField(L("report_comment_label"), text: $comment, axis: .vertical)
                        .lineLimit(3...6)
                        .onChange(of: comment) { _, new in
                            if new.count > Self.maxComment { comment = String(new.prefix(Self.maxComment)) }
                        }
                }
                if let error { Section { ErrorBanner(message: error) } }
            }
            .scrollContentBackground(.hidden)
            .synapScreen()
            .navigationTitle(L("report_title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(L("action_cancel")) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L("report_submit")) { send() }.disabled(reason == nil || isSending)
                }
            }
        }
    }

    private func send() {
        guard let reason else { return }
        isSending = true
        error = nil
        Task {
            defer { isSending = false }
            do {
                _ = try await app.client.reportAnswer(source: source, reason: reason, comment: comment, answer: answer)
                dismiss()
                app.show(L("report_sent"))
            } catch {
                self.error = error.userMessage(fallback: "error_report")
            }
        }
    }
}
