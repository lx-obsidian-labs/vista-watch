# Security Policy

## Reporting a vulnerability

Please do not publish exploitable details, credentials, personal data, or an unpatched vulnerability in a public issue or pull request.

Use GitHub's private vulnerability reporting / Security Advisory flow for this repository when it is enabled. If private reporting is unavailable, contact the repository owner through the GitHub organization profile and request a private security contact route. Include a concise impact summary, affected component, reproduction steps, and any safe proof of concept.

Allow maintainers reasonable time to investigate and prepare a fix before public disclosure. Do not access, modify, or retain other users' data while validating a report.

## Secret handling

- Never commit API keys, access tokens, passwords, private keys, keystores, signing properties, Firebase production configuration, or personal data.
- Keep NVIDIA/NIM credentials exclusively in server-side Cloudflare Worker Secrets. Never embed provider credentials in Android or iOS clients.
- Treat any value shipped in an APK, IPA, JavaScript bundle, or public repository as public, even if obfuscated.
- Use local ignored configuration or approved CI secret storage for build-time credentials. Use least-privilege tokens and rotate exposed credentials immediately.
- Do not paste secrets into issues, pull requests, workflow logs, screenshots, or documentation.
- Keep production signing material offline or in a dedicated, access-controlled signing environment.

## Vulnerability response

Maintainers should acknowledge reports, assess severity and affected versions, reproduce safely, prepare a fix, add regression coverage, and document remediation. Revoke or rotate compromised credentials before closing a report. Avoid publishing exploit details until affected users have a reasonable opportunity to update.

## Supported scope

This policy covers the Vista Watch source repository, its Android/iOS clients, backend functions, CI workflows, and first-party deployment configuration maintained here. Third-party services and content providers remain subject to their own security processes.
