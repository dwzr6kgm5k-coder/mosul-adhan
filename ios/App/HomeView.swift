import AlarmKit
import AVFoundation
import SwiftUI

enum Theme {
    static let green = Color(red: 0x1E / 255, green: 0x5B / 255, blue: 0x3F / 255)
    static let gold = Color(red: 0xE3 / 255, green: 0xBE / 255, blue: 0x4A / 255)
    static let background = Color(red: 0xF5 / 255, green: 0xF2 / 255, blue: 0xEA / 255)
}

enum Format {
    private static let months = ["كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران", "تموز", "آب",
                                 "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول"]
    private static let weekdays = ["الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"]

    static func time(_ date: Date) -> String {
        let c = PrayerTimes.calendar.dateComponents([.hour, .minute], from: date)
        let hour = c.hour! % 12 == 0 ? 12 : c.hour! % 12
        return String(format: "%d:%02d ", hour, c.minute!) + (c.hour! < 12 ? "ص" : "م")
    }

    static func day(_ date: Date) -> String {
        let c = PrayerTimes.calendar.dateComponents([.year, .month, .day, .weekday], from: date)
        return "\(weekdays[c.weekday! - 1]) \(c.day!) \(months[c.month! - 1]) \(String(c.year!))"
    }

    static func remaining(until date: Date, from now: Date) -> String {
        let minutes = max(0, Int((date.timeIntervalSince(now) / 60).rounded(.up)))
        let h = minutes / 60, m = minutes % 60
        return h > 0 ? "باقي \(h) ساعة و \(m) دقيقة" : "باقي \(m) دقيقة"
    }
}

struct HomeView: View {
    @Environment(\.scenePhase) private var phase
    @Environment(\.openURL) private var openURL
    @State private var authorization = AlarmManager.shared.authorizationState
    @State private var scheduled: Int?
    @State private var showSettings = false
    @State private var message: String?
    @State private var player: AVAudioPlayer?

    var body: some View {
        TimelineView(.periodic(from: .now, by: 20)) { context in
            ScrollView {
                VStack(spacing: 16) {
                    header(context.date)
                    VStack(spacing: 16) {
                        status
                        times(context.date)
                        buttons
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 24)
                }
            }
        }
        .background(alignment: .top) { Theme.green.frame(height: 400).ignoresSafeArea() }
        .background(Theme.background.ignoresSafeArea())
        .scrollBounceBehavior(.basedOnSize)
        .sheet(isPresented: $showSettings, onDismiss: { Task { await refresh() } }) {
            SettingsView().environment(\.layoutDirection, .rightToLeft)
        }
        .task(id: phase) {
            guard phase == .active else { return }
            await refresh()
        }
    }

    private func header(_ now: Date) -> some View {
        let next = nextAdhan(now)
        return VStack(spacing: 6) {
            Text("أذان الموصل").font(.title.bold()).foregroundStyle(.white)
            Text(Format.day(now)).font(.subheadline).foregroundStyle(.white.opacity(0.85))
            if let next {
                Text("\(next.prayer.name) \(Format.time(next.date))")
                    .font(.title2.bold()).foregroundStyle(Theme.gold).padding(.top, 8)
                Text(Format.remaining(until: next.date, from: now)).foregroundStyle(.white)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 24)
        .background(Theme.green)
    }

    @ViewBuilder private var status: some View {
        if authorization == .denied {
            VStack(spacing: 10) {
                Text("الأذان متوقف لأن المنبهات ممنوعة عن التطبيق. افتح الإعدادات وفعّل \"المنبهات\".")
                    .multilineTextAlignment(.center)
                Button("افتح الإعدادات") { openURL(URL(string: UIApplication.openSettingsURLString)!) }
                    .buttonStyle(.borderedProminent).tint(Theme.green)
            }
            .card(Color(red: 1, green: 0.945, blue: 0.84))
        } else if let scheduled, authorization == .authorized {
            Label(scheduled > 0 ? "الأذان مفعّل، حتى والجهاز صامت" : "ماكو أذان مجدول",
                  systemImage: scheduled > 0 ? "checkmark.circle.fill" : "exclamationmark.triangle.fill")
                .foregroundStyle(scheduled > 0 ? Theme.green : .red)
                .card()
                .accessibilityIdentifier("status")
        }
    }

    private func times(_ now: Date) -> some View {
        let today = PrayerTimes.day(for: now)
        let next = nextAdhan(now)
        return VStack(spacing: 0) {
            ForEach(Prayer.allCases) { prayer in
                let date = Settings.time(prayer, on: today)
                let isNext = next?.date == date
                HStack {
                    Text(prayer.name)
                    if prayer.hasAdhan && !Settings.isEnabled(prayer) {
                        Image(systemName: "bell.slash").font(.footnote).foregroundStyle(.secondary)
                    }
                    Spacer()
                    Text(Format.time(date)).monospacedDigit()
                }
                .font(isNext ? .title3.bold() : .title3)
                .foregroundStyle(isNext ? Theme.green : prayer.hasAdhan ? Color.black : .secondary)
                .padding(.vertical, 11)
                if prayer != .isha { Divider() }
            }
        }
        .card()
    }

    private var buttons: some View {
        VStack(spacing: 10) {
            HStack(spacing: 10) {
                Button { test() } label: { Text("جرّب المنبه").frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent)
                    .accessibilityIdentifier("test")
                Button { togglePlayer() } label: { Text("اسمع الصوت").frame(maxWidth: .infinity) }
                    .buttonStyle(.bordered)
            }
            if let message { Text(message).font(.footnote).multilineTextAlignment(.center).foregroundStyle(.black) }
            Button { showSettings = true } label: {
                Text("الإعدادات").frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            .accessibilityIdentifier("settings")
            Text("الأوقات على حساب صفحة مواقيت الصلاة لمدينة الموصل")
                .font(.footnote).foregroundStyle(.secondary).padding(.top, 6)
        }
        .controlSize(.large)
        .tint(Theme.green)
    }

    private func nextAdhan(_ now: Date) -> PlannedAdhan? {
        AdhanScheduler.plan(from: now, days: 2).min { $0.date < $1.date }
    }

    private func refresh() async {
        if AlarmManager.shared.authorizationState == .notDetermined {
            _ = try? await AlarmManager.shared.requestAuthorization()
        }
        authorization = AlarmManager.shared.authorizationState
        scheduled = await AdhanScheduler.shared.refresh()
    }

    private func test() {
        Task {
            do {
                try await AdhanScheduler.shared.scheduleTest(after: 10)
                message = "اقفل الشاشة هسه، ويأذن بعد 10 ثواني."
            } catch {
                message = "ما گدرت أشغّل المنبه. تأكد إن المنبهات مسموحة للتطبيق."
            }
        }
    }

    private func togglePlayer() {
        if let player, player.isPlaying { player.stop(); return }
        guard let url = Bundle.main.url(forResource: "adhan", withExtension: "caf") else { return }
        try? AVAudioSession.sharedInstance().setCategory(.playback)
        player = try? AVAudioPlayer(contentsOf: url)
        player?.play()
    }
}

private extension View {
    func card(_ color: Color = .white) -> some View {
        frame(maxWidth: .infinity)
            .padding(.horizontal, 16).padding(.vertical, 12)
            .background(color, in: .rect(cornerRadius: 16))
    }
}
