import SwiftUI
import Shared

/// Remote or local image with a branded gradient while loading or when there is no image.
struct TravelImage: View {
    let url: String?
    var accessibilityLabel: String?

    var body: some View {
        Group {
            if let url, let resolved = URL(string: url) {
                AsyncImage(url: resolved, transaction: Transaction(animation: .easeInOut(duration: 0.25))) { phase in
                    switch phase {
                    case let .success(image): image.resizable().scaledToFill()
                    default: placeholder
                    }
                }
            } else {
                placeholder
            }
        }
        .accessibilityLabel(accessibilityLabel ?? "")
        .accessibilityHidden(accessibilityLabel == nil)
    }

    private var placeholder: some View {
        ZStack {
            Brand.heroGradient
            Image(systemName: "mountain.2").font(.largeTitle).foregroundStyle(.white.opacity(0.7))
        }
    }
}

struct StatusBadge: View {
    let status: TripStatus

    var body: some View {
        Text(status.label)
            .font(.caption.weight(.semibold))
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(status.color, in: Capsule())
            .foregroundStyle(.white)
    }
}

struct TripCardView: View {
    let trip: Trip
    var imageUrl: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ZStack(alignment: .bottomLeading) {
                TravelImage(url: trip.coverImage ?? imageUrl)
                    .frame(height: 180)
                    .clipped()
                Brand.scrim
                VStack(alignment: .leading, spacing: 2) {
                    Text(trip.title).font(.display(.title2)).foregroundStyle(.white).lineLimit(1)
                    Text(trip.destination).font(.subheadline).foregroundStyle(.white.opacity(0.9)).lineLimit(1)
                }
                .padding(Spacing.md)
                StatusBadge(status: trip.status)
                    .padding(12)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            }
            .frame(height: 180)
            HStack {
                Label(Format.tripDates(trip), systemImage: "calendar")
                    .font(.subheadline)
                    .foregroundStyle(.primary)
                Spacer()
                Text(Format.moneyCompact(trip.totalBudget)).font(.subheadline.weight(.semibold)).foregroundStyle(.secondary)
            }
            .padding(.horizontal, Spacing.md)
            .padding(.vertical, 12)
        }
        .background(Color(.secondarySystemGroupedBackground))
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .shadow(color: .black.opacity(0.06), radius: 8, y: 2)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
    }
}

struct DestinationCardView: View {
    let destination: Destination
    var onToggleSaved: (() -> Void)?

    var body: some View {
        ZStack(alignment: .bottomLeading) {
            TravelImage(url: destination.imageUrl, accessibilityLabel: "Photo of \(destination.name)")
            Brand.scrim
            VStack(alignment: .leading, spacing: 2) {
                Text(destination.name).font(.headline).foregroundStyle(.white).lineLimit(1)
                Text(destination.country).font(.caption).foregroundStyle(.white.opacity(0.85)).lineLimit(1)
            }
            .padding(12)
            VStack {
                HStack(alignment: .top) {
                    RatingPill(rating: destination.rating)
                    Spacer()
                    if let onToggleSaved {
                        SaveButton(isSaved: destination.isSaved, name: destination.name, action: onToggleSaved)
                    }
                }
                Spacer()
            }
            .padding(8)
        }
        .aspectRatio(0.78, contentMode: .fit)
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
    }
}

struct SaveButton: View {
    let isSaved: Bool
    let name: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: isSaved ? "heart.fill" : "heart")
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(isSaved ? Brand.sunset : .white)
                .frame(width: 36, height: 36)
                .background(.black.opacity(0.28), in: Circle())
                .contentTransition(.symbolEffect(.replace))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(isSaved ? "Remove \(name) from saved" : "Save \(name)")
        .accessibilityValue(isSaved ? "Saved" : "Not saved")
        .sensoryFeedback(.selection, trigger: isSaved)
    }
}

struct RatingPill: View {
    let rating: Double

    var body: some View {
        Label(String(format: "%.1f", rating), systemImage: "star.fill")
            .font(.caption.weight(.semibold))
            .labelStyle(.titleAndIcon)
            .foregroundStyle(.black)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(.white.opacity(0.92), in: Capsule())
            .accessibilityLabel("Rated \(String(format: "%.1f", rating)) out of 5")
    }
}

struct BudgetCardView: View {
    let budget: BudgetSummary

    private var tint: Color {
        if budget.isOverBudget { return .red }
        if budget.usageFraction > 0.85 { return Brand.sunset }
        return Brand.ocean
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .bottom) {
                VStack(alignment: .leading) {
                    Text("Spent").font(.subheadline).foregroundStyle(.secondary)
                    Text(Format.money(budget.spent)).font(.display(.title2))
                }
                Spacer()
                VStack(alignment: .trailing) {
                    Text("of \(Format.money(budget.budget))").font(.subheadline).foregroundStyle(.secondary)
                    Text("\(budget.usagePercent)% used").font(.subheadline.weight(.semibold)).foregroundStyle(tint)
                }
            }
            ProgressView(value: min(max(budget.usageFraction, 0), 1))
                .tint(tint)
                .scaleEffect(x: 1, y: 2, anchor: .center)
                .accessibilityValue("\(budget.usagePercent) percent of budget used")
            Text(budget.isOverBudget
                 ? "Over budget by \(Format.money(budget.spent.minus(other: budget.budget)))"
                 : "\(Format.money(budget.remaining)) remaining")
                .font(.subheadline)
                .foregroundStyle(budget.isOverBudget ? .red : .secondary)
        }
        .padding(20)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 24, style: .continuous))
    }
}

struct StatTile: View {
    let value: String
    let label: String

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value).font(.display(.title3)).foregroundStyle(Brand.ocean).minimumScaleFactor(0.7).lineLimit(1)
            Text(label).font(.caption).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(Spacing.md)
        .background(Color(.tertiarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

struct SectionHeader: View {
    let title: String
    var actionTitle: String?
    var action: (() -> Void)?

    var body: some View {
        HStack {
            Text(title).font(.title3.weight(.semibold)).accessibilityAddTraits(.isHeader)
            Spacer()
            if let actionTitle, let action {
                Button(actionTitle, action: action).font(.subheadline.weight(.semibold)).tint(Brand.ocean)
            }
        }
    }
}

struct EmptyStateView: View {
    let systemImage: String
    let title: String
    let message: String
    var actionTitle: String?
    var action: (() -> Void)?

    var body: some View {
        ContentUnavailableView {
            Label(title, systemImage: systemImage)
        } description: {
            Text(message)
        } actions: {
            if let actionTitle, let action {
                Button(actionTitle, action: action).buttonStyle(.borderedProminent).tint(Brand.ocean)
            }
        }
    }
}

struct ErrorStateView: View {
    let message: String
    var retry: (() -> Void)?

    var body: some View {
        ContentUnavailableView {
            Label("Something went wrong", systemImage: "icloud.slash")
        } description: {
            Text(message)
        } actions: {
            if let retry { Button("Try again", action: retry) }
        }
    }
}

/// Wrapping layout for chips (travelers, tags, categories).
struct FlowLayout: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let maxWidth = proposal.width ?? .infinity
        var x: CGFloat = 0, y: CGFloat = 0, rowHeight: CGFloat = 0, width: CGFloat = 0
        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if x + size.width > maxWidth, x > 0 {
                y += rowHeight + spacing
                x = 0
                rowHeight = 0
            }
            x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
            width = max(width, x - spacing)
        }
        return CGSize(width: width, height: y + rowHeight)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, rowHeight: CGFloat = 0
        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if x + size.width > bounds.maxX, x > bounds.minX {
                y += rowHeight + spacing
                x = bounds.minX
                rowHeight = 0
            }
            subview.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(size))
            x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
        }
    }
}

struct ChipView: View {
    let title: String
    var systemImage: String?
    var isSelected: Bool = false

    var body: some View {
        HStack(spacing: 4) {
            if let systemImage { Image(systemName: systemImage).font(.caption) }
            Text(title).font(.subheadline)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 7)
        .background(isSelected ? Brand.ocean.opacity(0.18) : Color(.tertiarySystemFill), in: Capsule())
        .overlay(Capsule().stroke(isSelected ? Brand.ocean : .clear, lineWidth: 1))
        .foregroundStyle(isSelected ? Brand.ocean : .primary)
        .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : .isButton)
    }
}
