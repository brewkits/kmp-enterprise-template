import SwiftUI
import WidgetKit

/// Home-screen shortcuts into the app, mirroring Android's QuickActionsWidget. Each button is an
/// ordinary kmpbase:// deep link, so it goes through DeepLinkRouter, the auth guard and the app
/// lock like a link from anywhere else. It shows no balance on purpose: a home or lock screen is
/// visible to anyone holding the phone.
struct QuickActionsEntry: TimelineEntry {
    let date: Date
}

struct QuickActionsProvider: TimelineProvider {
    func placeholder(in context: Context) -> QuickActionsEntry { QuickActionsEntry(date: .now) }

    func getSnapshot(in context: Context, completion: @escaping (QuickActionsEntry) -> Void) {
        completion(QuickActionsEntry(date: .now))
    }

    // Static content: one entry, never refreshed.
    func getTimeline(in context: Context, completion: @escaping (Timeline<QuickActionsEntry>) -> Void) {
        completion(Timeline(entries: [QuickActionsEntry(date: .now)], policy: .never))
    }
}

struct QuickAction: Identifiable {
    let id: String
    let title: LocalizedStringKey
    let symbol: String
    let link: URL
}

/// Button → deep link. Every link must parse in DeepLinkRouter.
let quickActions = [
    QuickAction(id: "wallet", title: "Wallet", symbol: "creditcard", link: URL(string: "kmpbase://wallet")!),
    QuickAction(id: "apps", title: "Apps", symbol: "square.grid.2x2", link: URL(string: "kmpbase://apps")!),
    QuickAction(id: "split", title: "Split a bill", symbol: "person.2", link: URL(string: "kmpbase://miniapp/splitbill")!),
]

struct QuickActionsView: View {
    @Environment(\.widgetFamily) private var family

    var body: some View {
        let actions = family == .systemSmall ? Array(quickActions.prefix(2)) : quickActions
        VStack(alignment: .leading, spacing: 10) {
            Text(Bundle.main.object(forInfoDictionaryKey: "CFBundleDisplayName") as? String ?? "Tessly")
                .font(.headline)
                .foregroundStyle(.white)
            HStack(spacing: 8) {
                ForEach(actions) { action in
                    Link(destination: action.link) {
                        VStack(spacing: 4) {
                            Image(systemName: action.symbol).font(.title3)
                            Text(action.title).font(.caption).bold().lineLimit(1).minimumScaleFactor(0.8)
                        }
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .background(.white.opacity(0.2), in: RoundedRectangle(cornerRadius: 14))
                    }
                }
            }
        }
        .containerBackground(for: .widget) {
            LinearGradient(
                colors: [Color(red: 0.39, green: 0.40, blue: 0.95), Color(red: 0.55, green: 0.36, blue: 0.96)],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        }
    }
}

@main
struct QuickActionsWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "QuickActionsWidget", provider: QuickActionsProvider()) { _ in
            QuickActionsView()
        }
        .configurationDisplayName("Quick actions")
        .description("Open your wallet, mini-apps or the bill splitter in one tap. Shows no balance.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
