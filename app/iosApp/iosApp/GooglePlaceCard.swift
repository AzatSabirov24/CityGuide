import GooglePlacesSwift
import Shared
import SwiftUI
import UIKit

/// Карточка места от Google: рейтинг, фото, часы, отзывы.
struct GooglePlaceCard: View {
    @State var query: PlaceDetailsQuery
    let onError: () -> Void

    var body: some View {
        PlaceDetailsView(
            query: $query,
            configuration: PlaceDetailsConfiguration(content: Self.content, theme: Self.theme),
            placeDetailsCallback: { if $0.place == nil && $0.error != nil { onError() } }
        )
    }

    /// Без кода Plus: он только занимает место.
    private static let content = PlaceDetailsView.allContent.subtracting([.plusCode()])

    /// Цвета приложения.
    private static var theme: PlacesMaterialTheme {
        var theme = PlacesMaterialTheme()
        theme.color.surface = color(0xFEF7FF)
        theme.color.primary = color(0x6750A4)
        theme.color.primaryContainer = color(0xEADDFF)
        theme.color.onPrimaryContainer = color(0x21005D)
        theme.color.secondaryContainer = color(0xE8DEF8)
        theme.color.onSecondaryContainer = color(0x1D192B)
        return theme
    }

    private static func color(_ rgb: Int) -> Color {
        Color(
            red: Double(rgb >> 16 & 0xFF) / 255,
            green: Double(rgb >> 8 & 0xFF) / 255,
            blue: Double(rgb & 0xFF) / 255
        )
    }

    /// nil, если при сборке не было ключа: тогда показываем только свои данные.
    @MainActor
    static func makeFactory() -> ((String, @escaping () -> KotlinUnit) -> UIViewController)? {
        guard let key = Bundle.main.object(forInfoDictionaryKey: "GOOGLE_PLACES_KEY") as? String,
              !key.isEmpty, PlacesClient.provideAPIKey(key) else { return nil }
        return { googleId, onError in
            let card = GooglePlaceCard(query: PlaceDetailsQuery(identifier: .placeID(googleId)), onError: { _ = onError() })
            let controller = UIHostingController(rootView: card)
            // Приложение всегда светлое, а карточка следует за темой телефона
            controller.overrideUserInterfaceStyle = .light
            controller.view.backgroundColor = UIColor(theme.color.surface)
            return controller
        }
    }
}
