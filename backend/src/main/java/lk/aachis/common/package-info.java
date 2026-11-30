/**
 * Shared kernel: errors (RFC 9457), money, clock, pagination, audit, security, web.
 * OPEN so every other module may use its sub-packages.
 */
@ApplicationModule(type = ApplicationModule.Type.OPEN)
package lk.aachis.common;

import org.springframework.modulith.ApplicationModule;
