/* Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.flowable.engine.test.bpmn.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.activation.DataHandler;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import org.flowable.common.engine.api.FlowableException;
import org.flowable.common.engine.impl.history.HistoryLevel;
import org.flowable.common.engine.impl.util.CollectionUtil;
import org.flowable.engine.impl.test.HistoryTestHelper;
import org.flowable.engine.test.Deployment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * @author Joram Barrez
 * @author Tim Stephenson
 */
public class EmailServiceTaskTest extends EmailTestCase {

    @Test
    @Deployment
    public void testSimpleTextMail() throws Exception {
        String procId = runtimeService.startProcessInstanceByKey("simpleTextOnly").getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost", Collections.singletonList("kermit@activiti.org"),
                null);
        assertThat(message.getContentType()).isEqualTo("text/plain; charset=us-ascii");
        assertProcessEnded(procId);
    }

    @ParameterizedTest
    @MethodSource(value = "recipientsTest")
    @Deployment
    public void testDynamicRecipients(Object recipients) throws MessagingException {
        runtimeService.createProcessInstanceBuilder().processDefinitionKey("dynamicRecipients").variable("recipients", recipients).start();
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(6);
        MimeMessage mimeMessage = messages[0];

        assertThat(mimeMessage.getHeader("To", null)).isEqualTo("flowable@localhost, misspiggy@flowable.org");
        assertThat(mimeMessage.getHeader("Cc", null)).isEqualTo("flowable@localhost, misspiggy@flowable.org");
    }

    private static Stream<Arguments> recipientsTest() {
        return Stream.of(
                Arguments.of("flowable@localhost, misspiggy@flowable.org"),
                Arguments.of(Arrays.asList("flowable@localhost", "misspiggy@flowable.org")),
                Arguments.of(new ObjectMapper().createArrayNode().add("flowable@localhost").add("misspiggy@flowable.org"))
        );
    }

    @Test
    @Deployment(resources = "org/flowable/engine/test/bpmn/mail/EmailServiceTaskTest.testSimpleTextMail.bpmn20.xml")
    public void testSimpleTextMailCharset() throws Exception {
        Charset originalCharset = processEngineConfiguration.getMailServerDefaultCharset();

        try {
            processEngineConfiguration.setMailServerDefaultCharset(StandardCharsets.UTF_8);
            String procId = runtimeService.startProcessInstanceByKey("simpleTextOnly").getId();

            MimeMessage[] messages = greenMail.getReceivedMessages();
            assertThat(messages).hasSize(1);

            MimeMessage message = messages[0];
            assertThat(message.getContentType()).isEqualTo("text/plain; charset=UTF-8");
        } finally {
            processEngineConfiguration.setMailServerDefaultCharset(originalCharset);
        }
    }

    @Test
    @Deployment
    public void testSkipExpression() throws Exception {
        Map<String, Object> varMap = new HashMap<>();
        varMap.put("skip", true);
        varMap.put("_FLOWABLE_SKIP_EXPRESSION_ENABLED", true);
        String procId = runtimeService.startProcessInstanceByKey("simpleTextOnly", varMap).getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).isEmpty();

        assertProcessEnded(procId);
    }

    @Test
    @Deployment(resources="org/flowable/engine/test/bpmn/mail/EmailServiceTaskTest.testSkipExpression.bpmn20.xml")
    public void testSkipExpressionEnabledFalse() throws Exception {
        Map<String, Object> varMap = new HashMap<>();
        varMap.put("skip", true);
        varMap.put("_FLOWABLE_SKIP_EXPRESSION_ENABLED", false);
        String procId = runtimeService.startProcessInstanceByKey("simpleTextOnly", varMap).getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost", Collections.singletonList("kermit@flowable.org"), null);
        assertProcessEnded(procId);
    }

    @Test
    @Deployment(resources="org/flowable/engine/test/bpmn/mail/EmailServiceTaskTest.testSkipExpression.bpmn20.xml")
    public void testSkipExpressionSkipFalse() throws Exception {
        Map<String, Object> varMap = new HashMap<>();
        varMap.put("skip", false);
        varMap.put("_FLOWABLE_SKIP_EXPRESSION_ENABLED", true);
        String procId = runtimeService.startProcessInstanceByKey("simpleTextOnly", varMap).getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost", Collections.singletonList("kermit@flowable.org"), null);
        assertProcessEnded(procId);
    }

    @Test
    public void testSimpleTextMailWhenMultiTenant() throws Exception {
        String tenantId = "myEmailTenant";

        repositoryService.createDeployment()
                .addClasspathResource("org/flowable/engine/test/bpmn/mail/EmailSendTaskTest.testSimpleTextMail.bpmn20.xml")
                .tenantId(tenantId).deploy();
        String procId = runtimeService.startProcessInstanceByKeyAndTenantId("simpleTextOnly", tenantId).getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "activiti@myTenant.com", Collections.singletonList(
                "kermit@activiti.org"), null);
        assertProcessEnded(procId);

        deleteDeployments();
    }

    @Test
    @Deployment(resources = "org/flowable/engine/test/bpmn/mail/EmailSendTaskTest.testSimpleTextMail.bpmn20.xml", tenantId = "forceToEmailTenant")
    public void testSimpleTextMailWhenMultiTenantWithForceTo() throws Exception {
        String tenantId = "forceToEmailTenant";
        addMailServer(tenantId, "flowable@myTenant.com", "no-reply@myTenant.com");

        String procId = runtimeService.startProcessInstanceByKeyAndTenantId("simpleTextOnly", tenantId).getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@myTenant.com", Collections.singletonList(
            "no-reply@myTenant.com"), null);

        assertThat(Arrays.asList(messages))
            .extracting(this::getFrom, this::getFirstTo)
            .containsExactlyInAnyOrder(
                org.assertj.core.groups.Tuple.tuple("flowable@myTenant.com", "no-reply@myTenant.com")
            );

        assertProcessEnded(procId);
    }

    @Test
    public void testSimpleTextMailForNonExistentTenant() throws Exception {
        String tenantId = "nonExistentTenant";

        repositoryService.createDeployment()
                .addClasspathResource("org/flowable/engine/test/bpmn/mail/EmailSendTaskTest.testSimpleTextMail.bpmn20.xml")
                .tenantId(tenantId).deploy();
        String procId = runtimeService.startProcessInstanceByKeyAndTenantId("simpleTextOnly", tenantId).getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost", Collections.singletonList(
                "kermit@activiti.org"), null);
        assertProcessEnded(procId);

        deleteDeployments();
    }

    @Test
    public void testSimpleTextMailForNonExistentTenantWithForceTo() throws Exception {
        processEngineConfiguration.setMailServerForceTo("no-reply@flowable.org");
        String tenantId = "nonExistentTenant";

        repositoryService.createDeployment()
            .addClasspathResource("org/flowable/engine/test/bpmn/mail/EmailSendTaskTest.testSimpleTextMail.bpmn20.xml")
            .tenantId(tenantId).deploy();
        String procId = runtimeService.startProcessInstanceByKeyAndTenantId("simpleTextOnly", tenantId).getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost", Collections.singletonList(
            "no-reply@flowable.org"), null);
        assertProcessEnded(procId);

        deleteDeployments();
    }

    @Test
    @Deployment
    public void testSimpleTextMailMultipleRecipients() throws MessagingException {
        runtimeService.startProcessInstanceByKey("simpleTextOnlyMultipleRecipients");

        // 3 recipients == 3 emails in greenMail (one copy per envelope recipient)
        // Each copy has the same TO header containing all 3 recipients
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(3);

        // Verify that each message has all 3 recipients in the TO header
        for (MimeMessage message : messages) {
            Address[] toAddresses = message.getRecipients(MimeMessage.RecipientType.TO);
            assertThat(toAddresses).hasSize(3);
            assertThat(Arrays.stream(toAddresses)
                    .map(addr -> ((InternetAddress) addr).getAddress())
                    .collect(java.util.stream.Collectors.toList()))
                .containsExactlyInAnyOrder("fozzie@activiti.org", "kermit@activiti.org", "mispiggy@activiti.org");
        }
    }

    @Test
    @Deployment(resources = "org/flowable/engine/test/bpmn/mail/EmailServiceTaskTest.testSimpleTextMailMultipleRecipients.bpmn20.xml")
    public void testSimpleTextMailMultipleRecipientsAndForceTo() throws MessagingException {
        processEngineConfiguration.setMailServerForceTo("no-reply@flowable.org, no-reply2@flowable.org");
        runtimeService.startProcessInstanceByKey("simpleTextOnlyMultipleRecipients");

        // With forceTo, email is sent to 2 forced addresses instead of original 3
        // GreenMail receives 2 copies (one per envelope recipient)
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(2);

        // Verify that each message has the forced recipients in the TO header
        for (MimeMessage message : messages) {
            assertThat(getFrom(message)).isEqualTo("flowable@localhost");
            Address[] toAddresses = message.getRecipients(MimeMessage.RecipientType.TO);
            assertThat(toAddresses).hasSize(2);
            assertThat(Arrays.stream(toAddresses)
                    .map(addr -> ((InternetAddress) addr).getAddress())
                    .collect(java.util.stream.Collectors.toList()))
                .containsExactlyInAnyOrder("no-reply@flowable.org", "no-reply2@flowable.org");
        }
    }

    @Test
    @Deployment
    public void testTextMailExpressions() throws Exception {

        String sender = "mispiggy@activiti.org";
        String recipient = "fozziebear@activiti.org";
        String recipientName = "Mr. Fozzie";
        String subject = "Fozzie, you should see this!";

        Map<String, Object> vars = new HashMap<>();
        vars.put("sender", sender);
        vars.put("recipient", recipient);
        vars.put("recipientName", recipientName);
        vars.put("subject", subject);

        runtimeService.startProcessInstanceByKey("textMailExpressions", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, subject, "Hello " + recipientName + ", this is an e-mail", sender, Collections.singletonList(
                recipient), null);
    }

    @Test
    @Deployment
    public void testOnlyBccAddress() throws Exception {
        runtimeService.startProcessInstanceByKey("onlyBccAddress");

        // Email sent with only BCC=mispiggy
        // GreenMail receives 1 message (BCC is not visible in headers)
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        // BCC recipients are not visible in message headers
        assertEmailSend(message, false, "Hello world", "This is the content", "flowable@localhost", Collections.emptyList(),
            Collections.emptyList());
        assertThat(getFrom(message)).isEqualTo("flowable@localhost");
        // Verify no visible TO or CC recipients (BCC is stripped from headers)
        assertThat(message.getRecipients(MimeMessage.RecipientType.TO)).isNull();
        assertThat(message.getRecipients(MimeMessage.RecipientType.CC)).isNull();
    }

    @Test
    @Deployment
    public void testOnlyCcAddress() throws Exception {
        runtimeService.startProcessInstanceByKey("onlyCcAddress");

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEmailSend(messages[0], false, "Hello world", "This is the content", "flowable@localhost", Collections.emptyList(),
                Collections.singletonList("mispiggy@activiti.org"));

        assertThat(Arrays.asList(messages))
                .extracting(this::getFrom, this::getFirstTo)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("flowable@localhost", "mispiggy@activiti.org")
                );
    }

    @Test
    @Deployment
    public void testOnlyToAddress() throws Exception {
        runtimeService.startProcessInstanceByKey("onlyToAddress");

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEmailSend(messages[0], false, "Hello world", "This is the content", "flowable@localhost", Collections.singletonList("mispiggy@activiti.org"),
                Collections.emptyList());

        assertThat(Arrays.asList(messages))
                .extracting(this::getFrom, this::getFirstTo)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("flowable@localhost", "mispiggy@activiti.org")
                );
    }

    @Test
    @Deployment
    public void testCcAndBcc() throws Exception {
        runtimeService.startProcessInstanceByKey("ccAndBcc");

        // Email sent to: TO=kermit, CC=fozzie, BCC=mispiggy
        // GreenMail receives 3 copies (one per envelope recipient)
        // Each copy has same headers: TO=kermit, CC=fozzie (BCC is not in headers)
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(3);

        // Verify the first message content (all 3 copies have same headers)
        assertEmailSend(messages[0], false, "Hello world", "This is the content", "flowable@localhost", Collections.singletonList(
                "kermit@activiti.org"), Collections.singletonList("fozzie@activiti.org"));

        // All 3 messages should have the same FROM and same TO/CC headers
        for (MimeMessage message : messages) {
            assertThat(getFrom(message)).isEqualTo("flowable@localhost");
            Address[] toAddresses = message.getRecipients(MimeMessage.RecipientType.TO);
            assertThat(toAddresses).hasSize(1);
            assertThat(((InternetAddress) toAddresses[0]).getAddress()).isEqualTo("kermit@activiti.org");
            Address[] ccAddresses = message.getRecipients(MimeMessage.RecipientType.CC);
            assertThat(ccAddresses).hasSize(1);
            assertThat(((InternetAddress) ccAddresses[0]).getAddress()).isEqualTo("fozzie@activiti.org");
        }
    }

    @Test
    @Deployment(resources = "org/flowable/engine/test/bpmn/mail/EmailServiceTaskTest.testCcAndBcc.bpmn20.xml")
    public void testCcAndBccWithForceTo() throws Exception {
        processEngineConfiguration.setMailServerForceTo("no-reply@flowable");
        runtimeService.startProcessInstanceByKey("ccAndBcc");

        // With forceTo, all recipients (TO, CC, BCC) are replaced with "no-reply@flowable"
        // GreenMail receives messages (number depends on envelope recipients)
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSizeGreaterThanOrEqualTo(1);

        // Verify the message content - forced recipients in TO and CC
        assertEmailSend(messages[0], false, "Hello world", "This is the content", "flowable@localhost",
            Collections.singletonList("no-reply@flowable"),
            Collections.singletonList("no-reply@flowable"));

        // All messages should have the forced recipient in TO and CC headers
        for (MimeMessage message : messages) {
            assertThat(getFrom(message)).isEqualTo("flowable@localhost");
            Address[] toAddresses = message.getRecipients(MimeMessage.RecipientType.TO);
            assertThat(toAddresses).hasSize(1);
            assertThat(((InternetAddress) toAddresses[0]).getAddress()).isEqualTo("no-reply@flowable");
            Address[] ccAddresses = message.getRecipients(MimeMessage.RecipientType.CC);
            assertThat(ccAddresses).hasSize(1);
            assertThat(((InternetAddress) ccAddresses[0]).getAddress()).isEqualTo("no-reply@flowable");
        }
    }

    @Test
    @Deployment
    public void testHtmlMail() throws Exception {
        runtimeService.startProcessInstanceByKey("htmlMail", CollectionUtil.singletonMap("gender", "male"));

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        assertEmailSend(messages[0], true, "Test", "Mr. <b>Kermit</b>", "flowable@localhost", Collections.singletonList(
                "kermit@activiti.org"), null);
    }

    @Test
    @Deployment
    public void testHtmlMailWithGetOrDefaultVariableFunctions() throws Exception {
        runtimeService.startProcessInstanceByKey("htmlMail", CollectionUtil.singletonMap("gender", "male"));

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        String expectedMessage = "<html>\n"
                + "                <body>\n"
                + "                <ul>\n"
                + "                  <li><b>Currency:</b>unknown</li>\n"
                + "                  <li><b>Gender:</b>male</li>\n"
                + "                  </ul>\n"
                + "                </body>\n"
                + "              </html>";
        assertEmailSend(messages[0], true, "Test", expectedMessage, "flowable@localhost", Collections.singletonList(
                "kermit@flowable.org"), null);
    }

    @Test
    @Deployment
    public void testVariableTemplatedMail() throws Exception {
        Map<String, Object> vars = new HashMap<>();
        vars.put("gender", "male");
        vars.put("html", "<![CDATA[<html><body>Hello ${gender == 'male' ? 'Mr' : 'Ms' }. <b>Kermit</b><body></html>]]");
        runtimeService.startProcessInstanceByKey("variableTemplatedMail", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        assertEmailSend(messages[0], true, "Test", "Mr. <b>Kermit</b>", "flowable@localhost", Collections.singletonList(
                "kermit@activiti.org"), null);
    }

    @Test
    @Deployment
    public void testTextMailWithFileAttachment() throws Exception {
        HashMap<String, Object> vars = new HashMap<>();
        vars.put("attachmentsBean", new AttachmentsBean());
        runtimeService.startProcessInstanceByKey("textMailWithFileAttachment", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        assertThat(mm.getCount()).isEqualTo(2);
        String attachmentFileName = mm.getBodyPart(1).getDataHandler().getName();
        assertThat(attachmentFileName).isEqualTo(new AttachmentsBean().getFile().getName());
    }

    @Test
    @Deployment
    public void testTextMailWithFileAttachments() throws Exception {
        HashMap<String, Object> vars = new HashMap<>();
        vars.put("attachmentsBean", new AttachmentsBean());
        runtimeService.startProcessInstanceByKey("textMailWithFileAttachments", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        File[] files = new AttachmentsBean().getFiles();
        assertThat(mm.getCount()).isEqualTo(1 + files.length);
        for (int i = 0; i < files.length; i++) {
            String attachmentFileName = mm.getBodyPart(1 + i).getDataHandler().getName();
            assertThat(attachmentFileName).isEqualTo(files[i].getName());
        }
    }

    @Test
    @Deployment
    public void testTextMailWithFileAttachmentsByPath() throws Exception {
        HashMap<String, Object> vars = new HashMap<>();
        vars.put("attachmentsBean", new AttachmentsBean());
        runtimeService.startProcessInstanceByKey("textMailWithFileAttachmentsByPath", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        File[] files = new AttachmentsBean().getFiles();
        assertThat(mm.getCount()).isEqualTo(1 + files.length);
        for (int i = 0; i < files.length; i++) {
            String attachmentFileName = mm.getBodyPart(1 + i).getDataHandler().getName();
            assertThat(attachmentFileName).isEqualTo(files[i].getName());
        }
    }

    @Test
    @Deployment
    public void testTextMailWithDataSourceAttachment() throws Exception {
        String fileName = "file-name-to-be-displayed";
        String fileContent = "This is the file content";
        HashMap<String, Object> vars = new HashMap<>();
        vars.put("attachmentsBean", new AttachmentsBean());
        vars.put("fileContent", fileContent);
        vars.put("fileName", fileName);
        runtimeService.startProcessInstanceByKey("textMailWithDataSourceAttachment", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        assertThat(mm.getCount()).isEqualTo(2);
        String attachmentFileName = mm.getBodyPart(1).getDataHandler().getName();
        assertThat(attachmentFileName).isEqualTo(fileName);
    }

    @Test
    @Deployment
    public void testTextMailWithNotExistingFileAttachment() throws Exception {
        HashMap<String, Object> vars = new HashMap<>();
        vars.put("attachmentsBean", new AttachmentsBean());
        runtimeService.startProcessInstanceByKey("textMailWithNotExistingFileAttachment", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        MimeMessage message = messages[0];
        assertThat(message.getContent()).isNotExactlyInstanceOf(MimeMultipart.class);
    }

    @Test
    @Deployment
    public void testHtmlMailWithFileAttachment() throws Exception {
        HashMap<String, Object> vars = new HashMap<>();
        vars.put("attachmentsBean", new AttachmentsBean());
        vars.put("gender", "male");
        runtimeService.startProcessInstanceByKey("htmlMailWithFileAttachment", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        assertThat(mm.getCount()).isEqualTo(2);
        String attachmentFileName = mm.getBodyPart(1).getDataHandler().getName();
        assertThat(attachmentFileName).isEqualTo(new AttachmentsBean().getFile().getName());
    }

    @Test
    @Deployment
    public void testInvalidAddress() throws Exception {
        assertThatThrownBy(() -> runtimeService.startProcessInstanceByKey("invalidAddress").getId())
                .isInstanceOf(FlowableException.class)
                .as("Only a FlowableException is expected here");
    }

    @Test
    @Deployment
    public void testInvalidAddressWithoutException() throws Exception {
        String piId = runtimeService.startProcessInstanceByKey("invalidAddressWithoutException").getId();
        if (HistoryTestHelper.isHistoryLevelAtLeast(HistoryLevel.ACTIVITY, processEngineConfiguration)) {
            assertThat(historyService.createHistoricVariableInstanceQuery().processInstanceId(piId).variableName("emailError").singleResult()).isNotNull();
        }
    }

    @Test
    @Deployment
    public void testInvalidAddressWithoutExceptionVariableName() throws Exception {
        String piId = runtimeService.startProcessInstanceByKey("invalidAddressWithoutException").getId();
        if (HistoryTestHelper.isHistoryLevelAtLeast(HistoryLevel.ACTIVITY, processEngineConfiguration)) {
            assertThat(historyService.createHistoricVariableInstanceQuery().processInstanceId(piId).variableName("emailError").singleResult()).isNull();
        }
    }

    @Test
    @Deployment
    public void testMissingAnyRecipientAddress() {
        assertThatThrownBy(() -> runtimeService.startProcessInstanceByKey("missingAnyRecipientAddress"))
            .isInstanceOf(FlowableException.class)
            .hasMessage("No recipient could be found for sending email");
    }

    @Test
    @Deployment(resources = "org/flowable/engine/test/bpmn/mail/EmailServiceTaskTest.testMissingAnyRecipientAddress.bpmn20.xml")
    public void testMissingAnyRecipientAddressWithForceTo() {
        processEngineConfiguration.setMailServerForceTo("no-reply@flowable.org");
        assertThatThrownBy(() -> runtimeService.startProcessInstanceByKey("missingAnyRecipientAddress"))
            .isInstanceOf(FlowableException.class)
            .hasMessage("No recipient could be found for sending email");
    }

    // Helper methods for GreenMail

    private String getFrom(MimeMessage message) {
        try {
            Address[] from = message.getFrom();
            if (from != null && from.length > 0) {
                return ((InternetAddress) from[0]).getAddress();
            }
            return null;
        } catch (MessagingException e) {
            return null;
        }
    }

    private String getFirstTo(MimeMessage message) {
        try {
            Address[] recipients = message.getAllRecipients();
            if (recipients != null && recipients.length > 0) {
                return ((InternetAddress) recipients[0]).getAddress();
            }
            return null;
        } catch (MessagingException e) {
            return null;
        }
    }

    // Helper

    public static void assertEmailSend(MimeMessage mimeMessage, boolean htmlMail, String subject, String message, String from, List<String> to, List<String> cc) throws IOException {
        try {
            if (htmlMail) {
                assertThat(mimeMessage.getContentType()).contains("multipart/mixed");
            } else {
                assertThat(mimeMessage.getContentType()).contains("text/plain");
            }

            assertThat(mimeMessage.getHeader("Subject", null)).isEqualTo(subject);
            assertThat(mimeMessage.getHeader("From", null)).isEqualTo(from);
            assertThat(getMessage(mimeMessage)).contains(message);

            for (String t : to) {
                assertThat(mimeMessage.getHeader("To", null)).contains(t);
            }

            if (cc != null) {
                for (String c : cc) {
                    assertThat(mimeMessage.getHeader("Cc", null)).contains(c);
                }
            }

        } catch (MessagingException e) {
            fail(e.getMessage());
        }

    }

    public static String getMessage(MimeMessage mimeMessage) throws MessagingException, IOException {
        DataHandler dataHandler = mimeMessage.getDataHandler();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        dataHandler.writeTo(baos);
        baos.flush();
        return baos.toString().replaceAll("\r\n", "\n");
    }

}
