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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

/**
 * @author Joram Barrez
 * @author Falko Menge
 */
public class EmailSendTaskTest extends EmailTestCase {

    @Test
    @Deployment
    public void testSimpleTextMail() throws Exception {
        runtimeService.startProcessInstanceByKey("simpleTextOnly");

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost", Collections.singletonList("kermit@activiti.org"), null);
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
    @Deployment(resources = "org/flowable/engine/test/bpmn/mail/EmailSendTaskTest.testSimpleTextMailMultipleRecipients.bpmn20.xml")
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
        assertEmailSend(message, false, subject, "Hello " + recipientName + ", this is an e-mail", sender,
                Collections.singletonList(recipient), null);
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
        assertEmailSend(messages[0], false, "Hello world", "This is the content", "flowable@localhost", Collections.singletonList("kermit@activiti.org"),
                Collections.singletonList("fozzie@activiti.org"));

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
    @Deployment(resources = "org/flowable/engine/test/bpmn/mail/EmailSendTaskTest.testCcAndBcc.bpmn20.xml")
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
    @Deployment(resources = "org/flowable/engine/test/bpmn/mail/EmailSendTaskTest.testCcAndBccWithoutTo.bpmn20.xml")
    public void testCcAndBccWithoutTo() throws Exception {
        runtimeService.startProcessInstanceByKey("ccAndBccWithoutTo");

        // BPMN has two send tasks:
        // 1. First email with CC=fozzie (no TO)
        // 2. Second email with BCC=mispiggy (no TO)
        // GreenMail receives 2 messages (one per envelope recipient)
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(2);

        // Find the message with CC header (first email)
        MimeMessage ccMessage = null;
        MimeMessage bccMessage = null;
        for (MimeMessage message : messages) {
            Address[] ccAddresses = message.getRecipients(MimeMessage.RecipientType.CC);
            if (ccAddresses != null && ccAddresses.length > 0) {
                ccMessage = message;
            } else {
                bccMessage = message;
            }
        }

        // Verify the CC email
        assertThat(ccMessage).isNotNull();
        assertEmailSend(ccMessage, false, "Hello world", "This is the content", "flowable@localhost", null,
            Collections.singletonList("fozzie@activiti.org"));

        // Verify the BCC email (no visible recipients in headers)
        assertThat(bccMessage).isNotNull();
        assertThat(getFrom(bccMessage)).isEqualTo("flowable@localhost");
        assertThat(bccMessage.getRecipients(MimeMessage.RecipientType.TO)).isNull();
        assertThat(bccMessage.getRecipients(MimeMessage.RecipientType.CC)).isNull();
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
    public void testHtmlMail() throws Exception {
        runtimeService.startProcessInstanceByKey("htmlMail", CollectionUtil.singletonMap("gender", "male"));

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        assertEmailSend(messages[0], true, "Test", "Mr. <b>Kermit</b>", "flowable@localhost", Collections.singletonList("kermit@activiti.org"), null);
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
    public void testMissingAnyRecipientAddress() {
        assertThatThrownBy(() -> runtimeService.startProcessInstanceByKey("missingAnyRecipientAddress"))
            .isInstanceOf(FlowableException.class)
            .hasMessage("No recipient could be found for sending email");
    }

    @Test
    @Deployment(resources = "org/flowable/engine/test/bpmn/mail/EmailSendTaskTest.testMissingAnyRecipientAddress.bpmn20.xml")
    public void testMissingAnyRecipientAddressWithForceTo() {
        processEngineConfiguration.setMailServerForceTo("no-reply@flowable.org");
        assertThatThrownBy(() -> runtimeService.startProcessInstanceByKey("missingAnyRecipientAddress"))
            .isInstanceOf(FlowableException.class)
            .hasMessage("No recipient could be found for sending email");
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

    private void assertEmailSend(MimeMessage mimeMessage, boolean htmlMail, String subject, String message, String from, List<String> to, List<String> cc) throws IOException {
        try {
            if (htmlMail) {
                assertThat(mimeMessage.getContentType()).contains("multipart/mixed");
            } else {
                assertThat(mimeMessage.getContentType()).contains("text/plain");
            }

            assertThat(mimeMessage.getHeader("Subject", null)).isEqualTo(subject);
            assertThat(mimeMessage.getHeader("From", null)).isEqualTo(from);
            assertThat(getMessage(mimeMessage)).contains(message);

            if(to != null) {
                for (String t : to) {
                    assertThat(mimeMessage.getHeader("To", null)).contains(t);
                }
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

    protected String getMessage(MimeMessage mimeMessage) throws MessagingException, IOException {
        DataHandler dataHandler = mimeMessage.getDataHandler();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        dataHandler.writeTo(baos);
        baos.flush();
        return baos.toString();
    }

}
