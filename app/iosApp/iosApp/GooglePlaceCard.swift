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

    /// Цвета приложения для светлой и тёмной темы.
    private static var theme: PlacesMaterialTheme {
        var theme = PlacesMaterialTheme()
        theme.color.surface = color(0xFEF7FF, dark: 0x141218)
        theme.color.primary = color(0x6750A4, dark: 0xD0BCFF)
        theme.color.primaryContainer = color(0xEADDFF, dark: 0x4F378B)
        theme.color.onPrimaryContainer = color(0x21005D, dark: 0xEADDFF)
        theme.color.secondaryContainer = color(0xE8DEF8, dark: 0x4A4458)
        theme.color.onSecondaryContainer = color(0x1D192B, dark: 0xE8DEF8)
        return theme
    }

    private static func color(_ light: Int, dark: Int) -> Color {
        Color(uiColor: UIColor { traits in
            let rgb = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(
                red: CGFloat(rgb >> 16 & 0xFF) / 255,
                green: CGFloat(rgb >> 8 & 0xFF) / 255,
                blue: CGFloat(rgb & 0xFF) / 255,
                alpha: 1
            )
        })
    }

    /// nil, если при сборке не было ключа: тогда показываем только свои данные.
    @MainActor
    static func makeFactory() -> ((String, @escaping () -> KotlinUnit) -> UIViewController)? {
        guard let key = Bundle.main.object(forInfoDictionaryKey: "GOOGLE_PLACES_KEY") as? String,
              !key.isEmpty, PlacesClient.provideAPIKey(key) else { return nil }
        return { googleId, onError in
            let card = GooglePlaceCard(query: PlaceDetailsQuery(identifier: .placeID(googleId)), onError: { _ = onError() })
            let controller = UIHostingController(rootView: card)
            controller.view.backgroundColor = UIColor(theme.color.surface)
            return controller
        }
    }
}
