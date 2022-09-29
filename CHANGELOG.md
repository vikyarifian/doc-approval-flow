# Changelog

All notable changes to `doc-approval-flow` will be documented in this file.

## [1.1.0] - 2022-11-14
### Added
- Automated PDF stamp watermark generation on fully approved documents.
- Department-based directory structure for network storage file uploads.
- Email reminder mechanism for approvals pending over 48 hours.

### Fixed
- Monetary threshold calculation bug for regional currency formats.
- Pagination issue on manager dashboard when filtering by rejected status.

## [1.0.0] - 2022-08-20
### Added
- Initial release for internal deployment.
- Multi-tier approval matrix based on department and amount thresholds.
- Draft creation and PDF attachment upload support.
- Sequential manager sign-off workflow with rejection comments.
- Basic dashboard for pending approval tracking.