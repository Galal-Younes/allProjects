"""Open-set identification metrics. Rates are undefined when their denominator is zero."""
from dataclasses import dataclass


@dataclass
class Metrics:
    genuine: int = 0
    unknown: int = 0
    rejected_genuine: int = 0
    wrong_identity: int = 0
    accepted_unknown: int = 0

    def record(self, expected: str | int | None, predicted: str | int | None) -> None:
        if expected is None:
            self.unknown += 1
            self.accepted_unknown += int(predicted is not None)
        else:
            self.genuine += 1
            self.rejected_genuine += int(predicted is None)
            self.wrong_identity += int(predicted is not None and predicted != expected)

    def rates(self) -> dict[str, float | None]:
        return {
            "false_acceptance_rate": self.accepted_unknown / self.unknown if self.unknown else None,
            "false_rejection_rate": self.rejected_genuine / self.genuine if self.genuine else None,
            "misidentification_rate": self.wrong_identity / self.genuine if self.genuine else None,
            "false_negative_identification_rate": (
                (self.rejected_genuine + self.wrong_identity) / self.genuine if self.genuine else None
            ),
        }
