# Security policy

## Reporting a vulnerability

Please report security problems privately with GitHub's **private vulnerability reporting**: open the repository's
**Security** tab and choose **Report a vulnerability**. Do not open a public issue for a security problem.

Include the app version (App > About), what you did, what you expected and what happened. This is a hobby project, so
replies can take a few days.

## Scope

In scope:

- **The read-only rule.** The app must never write to the car: no vehicle setters or requests, no camera open, no wake lock,
  no boot start. `ClassGate`, `ReflectGate` and `ProbeTests` enforce this on every build. A way around them is a vulnerability.
- **Permissions.** The APK asks for exactly nine permissions (`app/build.sh` checks the list), with `INTERNET` restricted by `ClassGate` to `GitHubClient` (HTTPS GitHub hosts only) and the car readings probe strictly offline. An extra permission, or
  a feature that needs one without being declared, is a vulnerability.
- Leaks of location, keys or personal data from the app or from the tools in `tools/`.

Out of scope: the car's own software, ECARX or Zeekr services, and anything that needs physical access to an unlocked head unit.

## Keys

Signing keys and `app/keys.properties` are never part of this repository. If you find one in it, report it the same way.
