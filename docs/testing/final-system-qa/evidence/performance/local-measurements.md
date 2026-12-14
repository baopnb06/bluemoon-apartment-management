# Local performance and stability observations

The API harness timed the request through reading its response body. Values below use successful responses for the final case observations. Samples are small, with other QA activity running on the same workstation.

| Workflow | Samples | Observed range, ms | Largest response, bytes |
|---|---:|---:|---:|
| Sign-in | 4 | 108–207 | 239 |
| Apartment list | 2 | 93–294 | 3,090 |
| Resident list | 1 | 262 | 11,049 |
| Household invoice list | 1 | 53 | 1,837 |
| Financial report | 1 | 24 | 10,474 |
| Apartment bulk write | 1 | 194 | 12 |
| Contribution confirmation including repeats | 6 | 20–92 | 76 |

Chrome recorded approximately 136 ms to headers for the QR confirmation session login and 72 ms for the confirmation request. The desktop polling flow displayed the paid invoice. The captured V2 network sample had no uncaught page exceptions or network-level API failures. The logged console error came from the intentional 403 QR ownership check. Dashboard and invoice screenshots confirmed rendering after loading. Backend suites emitted expected MySQL deadlock retry logs during bounded concurrency tests, with no failing assertions in the final runs. The Spring Boot process started in approximately 56 seconds on this workstation, including fresh Flyway and Hibernate initialization.

No production capacity, load or soak result was inferred. The backend, original frontend and redesigned production builds succeeded. Original CRA reported ESLint warnings. Flyway 10.20.1 warned that its most recently tested MySQL version was 8.1 while the tested database was 8.4.13.

[Browser timing log](browser-traffic.jsonl) · [API timing and payload sizes](../api/workflows.jsonl) · [Backend startup](../backend/live-startup.log) · [Original frontend build](../frontend/v1-build.log)
