import Foundation
import Shared

/// A Swift-native error for the presentation layer. Only user-safe text is exposed; the underlying
/// Kotlin error is kept for logging.
struct SharedError: Error, Equatable {
    enum Kind: Equatable {
        case database, network, serialization, validation, notFound, unknown
    }

    let kind: Kind
    let message: String
    /// Field-level messages for forms, keyed by the shared `ValidationError.Field` name.
    let fieldErrors: [String: String]

    init(kind: Kind, message: String, fieldErrors: [String: String] = [:]) {
        self.kind = kind
        self.message = message
        self.fieldErrors = fieldErrors
    }
}

enum SharedErrorMapper {
    static func map(_ error: AppError) -> SharedError {
        switch error {
        case let validation as AppError.Validation:
            var fields: [String: String] = [:]
            for item in validation.errors where fields[item.field.name] == nil {
                fields[item.field.name] = item.message
            }
            return SharedError(kind: .validation, message: validation.userMessage, fieldErrors: fields)
        case is AppError.Database:
            return SharedError(kind: .database, message: error.userMessage)
        case is AppError.Network:
            return SharedError(kind: .network, message: error.userMessage)
        case is AppError.Serialization:
            return SharedError(kind: .serialization, message: error.userMessage)
        case is AppError.NotFound:
            return SharedError(kind: .notFound, message: error.userMessage)
        default:
            return SharedError(kind: .unknown, message: error.userMessage)
        }
    }

    /// Errors thrown by Kotlin suspend functions arrive as `NSError`; cancellation is not an error to show.
    static func map(_ error: Error) -> SharedError? {
        if error is CancellationError { return nil }
        if let shared = error as? SharedError { return shared }
        return SharedError(kind: .unknown, message: "Something went wrong. Please try again.")
    }
}
