# Privacy notes for the current prototype

These notes describe the checked source code, not a privacy certification or legal-compliance claim. The Android app and static web demo have different behavior.

## Android app

Most checks are initiated by the user and run locally. The app does not read SMS, WhatsApp, contacts, calls, or bank notifications as part of the reviewed flows. Camera scanning is user-started and parses the QR locally.

The local Room database can retain check-history summaries and payee-ledger data on the device. New ledger entries default to unknown provenance. Some payee rows are synthetic demo data; a user's local “known” mark is not verification by a bank, payment provider, or government registry. The app does not establish that a payment occurred.

Gemini cloud sharing is off by default. If the user turns it on, the current message and up to 11 recent user/model turns can be sent to Google's Gemini service. The app applies pattern-based redaction to each outbound turn, but redaction is best-effort and can miss sensitive text. Search or Maps grounding can also be requested when those options are enabled. Review the message and history before opting in.

The audio-recording control is a no-op in the current source; audio is not recorded or uploaded. The Android evidence-export action is unavailable in this build: it does not generate a file, attach evidence, submit a report, contact a bank, or preserve chain of custody.

## Web demo

The browser rules and sample ledger run in the page. The payee table is explicitly synthetic. Its handoff button is a simulation and cannot start a UPI transfer. The incident-note page makes a local draft; it does not submit it. Redaction is best-effort, so review the result before copying or downloading.

## Practical cautions

Do not treat a heuristic score, a saved-contact mark, a QR parse, a file hash, or a generated draft as proof that a person, recipient, payment, or report is genuine. Use the relevant bank or official service through a contact method you independently obtain.
