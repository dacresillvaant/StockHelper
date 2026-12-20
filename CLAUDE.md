# Stock Assistant

Spring Boot 3.4.3 / Java 17, PostgreSQL + Flyway (`ddl-auto: validate`), WebFlux `WebClient`, Playwright, Mailgun, TestNG + Mockito. Deployed on a Hetzner VPS.

- Build and test: `./mvnw test` (Surefire runs TestNG).
- The user does all git operations (commit, push, branches) themselves.

## House coding conventions

Apply to all new and edited code, main and test. Reviews (`/code-review`, `/java-code-review`) flag violations in changed lines.

### 1. Constructor style
Spring beans use a single `@Autowired` public constructor that assigns each dependency with `this.x = x;` (like `YahooFinanceAnalystInsightsService`). No second constructor that delegates via `this(...)`, including test-only ones. Tests construct the class explicitly with that same constructor.

Time: call `LocalDateTime.now()` / `LocalDate.now()` directly. No injected `Clock` bean; tests check times with before/after bounds instead of a fixed clock.

### 2. Dependency variable naming
Name every injected dependency after its class in lower camel case: `ResearchItemRepository researchItemRepository`, `TelegramMessageParser telegramMessageParser`, `TelegramProperties telegramProperties`. Never shortened or generic names like `repository`, `repo`, `parser` or `properties`. Applies to fields, constructor parameters, `@Mock` fields, the class-under-test field in tests, and test locals that hold such an object.

### 3. No nested method calls
Don't call a method inside another method's argument list. Extract the result into a well-named local variable (or a constant), then pass that variable.

```java
// Bad
reply(chatId, messageId, capture(chatId, messageId, parsed.get()));

// Good
ParsedMessage parsedMessage = parsed.get();
String replyText = capture(chatId, messageId, parsedMessage);
reply(chatId, messageId, replyText);
```

Covers service/helper calls, `Optional.get()`, `LocalDateTime.now()`, `Map.of`/`List.of` factories, `Comparator` factories, `trim()`/`toLowerCase()`/`toMillis()` conversions, computed index expressions, builder arguments, and the call under test inside `assertEquals`/`assertTrue`.

Allowed: plain getters and record accessors as arguments (`parsed.url()`, `item.getId()`). Also left as-is: arguments of `log.*` calls, fluent/reactive/stream chains and lambdas, constructors (`new X(...)`), and Mockito idioms (`when(mock.m(any()))`, `verify(...)`, `captor.capture()`) that can't be written otherwise.

Also allowed: a call to a static method of one of the project's utility classes (`Utils`, `WebClientLoggingUtil`, `MailTemplateFactory`, ...) when it is the **only** argument, e.g. `exchangeFilterFunctions.add(WebClientLoggingUtil.logRequest())`. Its own arguments still follow this rule. JDK/library factories (`List.of`, `LocalDateTime.now()`, ...) stay covered.

### 4. Empty record body
A record with nothing in its body ends with `{}` on the same line:

```java
public record TelegramChat(long id, TelegramChatType type) {}
```

When the component list wraps over several lines, the closing `) {}` stays together on the last line. Records that do have a body (methods, compact constructor) keep the normal multi-line braces.

### 5. Lombok constructors
Enums and other non-Spring-bean classes whose constructor only assigns fields use Lombok `@AllArgsConstructor`, plus `@Getter` instead of hand-written getters. Annotations a getter needs can usually go on the field (e.g. Jackson `@JsonValue` on the field). Example: `TelegramChatType` (`@Getter @AllArgsConstructor`, `@JsonValue private final String value;`).

Not for Spring beans (they keep rule 1), not for exceptions (their constructors call `super(message)`), and records don't need it.

### 6. No public-to-public calls
Inside one class, a public method must not call another public method of that class (e.g. `logRequest()` → `logSensitiveRequest(Level.INFO)`). When public methods share logic, move it into a private method that each public method calls. Example: in `WebClientLoggingUtil`, `logRequest()` and `logSensitiveRequest(...)` both call private `createRequestLogger(...)`. Calling public methods of other classes is fine.

### 7. No `var`
Never use `var`; declare local variables with their explicit type.

### 8. Javadoc and comments explain why
Write Javadoc and comments only where they explain something the code can't show: a reason, a constraint, a trade-off or a gotcha (e.g. "the bot token is in the URL path, so never log it", "must be longer than the long-poll timeout"). No Javadoc that restates the code, such as a class summary on a properties holder, field descriptions that repeat the name, or "returns the X" on getters. When in doubt, leave it out.
