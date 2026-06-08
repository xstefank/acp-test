package org.acme.acp;

import io.quarkiverse.agentclientprotocol.sdk.client.AcpClient;
import io.quarkiverse.agentclientprotocol.sdk.client.AcpSyncClient;
import io.quarkiverse.agentclientprotocol.sdk.client.transport.AgentParameters;
import io.quarkiverse.agentclientprotocol.sdk.client.transport.StdioAcpClientTransport;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.ContentChunk;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.InitializeResponse;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.NewSessionRequest;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.NewSessionResponse;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.PromptRequest;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.PromptResponse;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.RequestPermissionRequest;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.RequestPermissionResponse;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.SessionNotification;
import io.quarkiverse.agentclientprotocol.sdk.spec.schema.v1.TextContent;

import java.nio.file.Path;
import java.util.List;

/**
 * Demonstrates how to call acp-java-client programmatically.
 *
 * This is the pattern we want to replicate inside the Quarkus CLI
 * "quarkus migrate" command.
 *
 * Prerequisites:
 *   - An ACP-compatible agent installed (e.g. claude-agent-acp, opencode, gemini)
 *   - acp-java-client built locally (mvn install -DskipTests in that repo)
 *
 * Run:
 *   mvn compile exec:java -Dexec.mainClass=org.acme.acp.AcpMigrateDemo \
 *     -Dexec.args="--workspace /path/to/project --agent claude"
 */
public class AcpMigrateDemo {

    public static void main(String[] args) throws Exception {
        // Parse args (simplified — real CLI would use picocli like quarkus CLI)
        String workspacePath = ".";
        String agentBinary = "claude-agent-acp"; // or "opencode", "gemini"
        String[] agentArgs = {};                   // "acp" for opencode
        String prompt = buildMigrationPrompt(workspacePath);

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--workspace" -> workspacePath = args[++i];
                case "--agent"     -> agentBinary = args[++i];
                case "--prompt"    -> prompt = args[++i];
            }
        }

        System.out.println("Workspace : " + Path.of(workspacePath).toAbsolutePath());
        System.out.println("Agent     : " + agentBinary);
        System.out.println("Prompt    : " + prompt);
        System.out.println();

        // 1. Configure the agent subprocess
        AgentParameters agentParams = AgentParameters.builder(agentBinary)
                .args(agentArgs)
                // Pass any env vars the agent needs, e.g. for Vertex AI:
                // .addEnvVar("ANTHROPIC_VERTEX_PROJECT_ID", System.getenv("ANTHROPIC_VERTEX_PROJECT_ID"))
                .build();

        // 2. Create the stdio transport
        StdioAcpClientTransport transport = new StdioAcpClientTransport(agentParams);

        // 3. Build a sync client; the constructor blocks until the agent process is ready
        try (AcpSyncClient client = AcpClient.sync(transport)
                // Stream updates to stdout as the agent works
                .sessionUpdateConsumer(AcpMigrateDemo::handleUpdate)
                // Auto-accept all permission requests (same as --permission-mode allow_always)
                .permissionRequestHandler(req -> new RequestPermissionResponse(
                        req.options().get(0).optionId()))
                .build()) {

            // 4. ACP handshake
            InitializeResponse init = client.initialize();
            String agentName = init.agentInfo() != null ? init.agentInfo().name() : "unknown";
            String agentVersion = init.agentInfo() != null ? init.agentInfo().version() : "unknown";
            System.out.println("Connected to: " + agentName + " " + agentVersion);

            // 5. Open a session rooted at the project directory
            NewSessionResponse session = client.newSession(
                    new NewSessionRequest(workspacePath, List.of()));
            System.out.println("Session: " + session.sessionId());

            // 6. Send the migration prompt and wait for completion
            PromptResponse response = client.prompt(
                    new PromptRequest(List.of(new TextContent(prompt)), session.sessionId()));

            System.out.println("\nDone. Stop reason: " + response.stopReason());
        }
    }

    private static void handleUpdate(SessionNotification notification) {
        // The discriminator is stored in _meta by the client (e.g. "agent_message_chunk", "tool_call", ...)
        String updateType = notification.meta() != null
                ? String.valueOf(notification.meta().get("sessionUpdate"))
                : null;

        Object update = notification.update();

        // agent_message_chunk / agent_thought_chunk / user_message_chunk → ContentChunk
        if (update instanceof ContentChunk chunk) {
            if ("agent_message_chunk".equals(updateType)) {
                // content is typically a String for text chunks
                System.out.print(chunk.content());
            }
        }
        // Other types: ToolCall, ToolCallUpdate, Plan, UsageUpdate, SessionInfoUpdate, etc.
    }

    private static String buildMigrationPrompt(String workspacePath) {
        return """
                You are a Java migration expert. Migrate this Spring Boot project to Quarkus.

                Project location: %s

                Steps to follow:
                1. Replace spring-boot-starter-parent with io.quarkus.platform:quarkus-bom
                2. Replace Spring MVC (@RestController, @GetMapping, etc.) with Jakarta REST (JAX-RS)
                3. Replace Spring Data JPA repositories with Panache (PanacheRepository or active-record)
                4. Replace application.properties Spring keys with Quarkus equivalents
                5. Remove @SpringBootApplication and add quarkus-maven-plugin to pom.xml
                6. Run `./mvnw verify` at the end to confirm the project compiles

                Make all changes directly to the project files.
                """.formatted(workspacePath);
    }
}
