import SwiftUI

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }
}

enum Theme {
    static let background = Color(hex: 0x0E1011)
    static let card = Color(hex: 0x1A1D1F)
    static let divider = Color(hex: 0x2A2E31)
    static let text = Color(hex: 0xF2F4F3)
    static let secondary = Color(hex: 0x9BA1A6)
    static let accent = Color(hex: 0x34C98E)
    static let onAccent = Color(hex: 0x0B1A14)
    static let hero = Color(hex: 0x0B6E4F)
    static let heroOver = Color(hex: 0x8A2C2C)
    static let softGreen = Color(hex: 0x13392B)
    static let softGreenText = Color(hex: 0x8BE8C0)
}

extension PayCategory {
    var color: Color {
        switch self {
        case .bills: return Theme.secondary
        case .food: return Color(hex: 0xF0A15E)
        case .personal: return Color(hex: 0x7FA8F0)
        case .other: return Color(hex: 0xC9A7F0)
        }
    }

    var selectedBackground: Color {
        switch self {
        case .bills: return Color(hex: 0x2A2E31)
        case .food: return Color(hex: 0x3A2615)
        case .personal: return Color(hex: 0x1C2A44)
        case .other: return Color(hex: 0x2E2440)
        }
    }
}

extension Double {
    /// £855.00
    var money: String {
        formatted(.currency(code: "GBP"))
    }

    /// £855 for whole pounds, £855.50 otherwise
    var moneyShort: String {
        if self == self.rounded() {
            return formatted(.currency(code: "GBP").precision(.fractionLength(0)))
        }
        return money
    }
}

/// Turns what was typed ("£2,450.50") into a number.
func parseAmount(_ text: String) -> Double? {
    let cleaned = text
        .replacingOccurrences(of: "£", with: "")
        .replacingOccurrences(of: ",", with: "")
        .trimmingCharacters(in: .whitespaces)
    return Double(cleaned)
}

/// A number ready to edit in a text field: "2450" or "2450.50".
func editText(_ value: Double) -> String {
    if value == value.rounded() { return String(Int(value)) }
    return String(format: "%.2f", value)
}

/// 1 → "1st", 22 → "22nd"
func ordinal(_ number: Int) -> String {
    let formatter = NumberFormatter()
    formatter.numberStyle = .ordinal
    formatter.locale = Locale(identifier: "en_GB")
    return formatter.string(from: NSNumber(value: number)) ?? "\(number)"
}

extension View {
    func card(radius: CGFloat = 18) -> some View {
        self
            .background(Theme.card)
            .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
    }
}

struct SectionLabel: View {
    let text: String
    var body: some View {
        Text(text.uppercased())
            .font(.footnote.weight(.bold))
            .foregroundStyle(Theme.secondary)
            .padding(.leading, 4)
    }
}

struct ChoiceRow: View {
    let title: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack {
                Text(title).foregroundStyle(Theme.text)
                Spacer()
                Image(systemName: selected ? "checkmark.circle.fill" : "circle")
                    .font(.title3)
                    .foregroundStyle(selected ? Theme.accent : Theme.secondary)
            }
            .padding(16)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

struct PrimaryButton: View {
    let title: String
    var enabled: Bool = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.headline)
                .frame(maxWidth: .infinity)
                .frame(height: 56)
                .background(enabled ? Theme.accent : Theme.divider)
                .foregroundStyle(enabled ? Theme.onAccent : Theme.secondary)
                .clipShape(Capsule())
        }
        .disabled(!enabled)
    }
}
