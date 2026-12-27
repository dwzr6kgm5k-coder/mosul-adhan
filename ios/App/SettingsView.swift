import SwiftUI

struct SettingsView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var enabled = Prayer.allCases.map(Settings.isEnabled)
    @State private var offsets = Prayer.allCases.map(Settings.offset)

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    ForEach(Prayer.allCases.filter(\.hasAdhan)) { p in
                        Toggle("أذان \(p.name)", isOn: $enabled[p.rawValue])
                            .onChange(of: enabled[p.rawValue]) { _, on in Settings.setEnabled(p, on) }
                    }
                }
                Section {
                    ForEach(Prayer.allCases) { p in
                        Stepper(value: $offsets[p.rawValue], in: -60...60) {
                            HStack {
                                Text(p.name)
                                Spacer()
                                Text(offsets[p.rawValue] == 0 ? "0" : String(format: "%+d", offsets[p.rawValue]))
                                    .monospacedDigit().foregroundStyle(.secondary)
                                    .environment(\.layoutDirection, .leftToRight)
                            }
                        }
                        .onChange(of: offsets[p.rawValue]) { _, minutes in Settings.setOffset(p, minutes) }
                    }
                } header: {
                    Text("تعديل الدقائق")
                } footer: {
                    Text("خليها صفر حتى تبقى نفس حساب الصفحة.")
                }
            }
            .navigationTitle("الإعدادات")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("تم") { dismiss() } } }
        }
        .tint(Theme.green)
    }
}
