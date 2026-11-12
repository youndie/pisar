import Testing
@testable import Companion

@Test func aMinorDifferenceIsCompatible() {
    #expect(ProtocolVersion(major: 0, minor: 1).isCompatible(with: ProtocolVersion(major: 0, minor: 2)))
}

@Test func aMajorDifferenceIsRefused() {
    #expect(!ProtocolVersion(major: 0, minor: 1).isCompatible(with: ProtocolVersion(major: 1, minor: 0)))
}
