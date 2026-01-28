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
package org.flowable.cmmn.test.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.Serializable;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import jakarta.activation.DataHandler;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import org.apache.commons.lang3.Validate;
import org.flowable.cmmn.engine.test.CmmnDeployment;
import org.flowable.cmmn.engine.test.FlowableCmmnTestCase;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.jupiter.api.Tag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;

/**
 * @author Joram Barrez
 */
@Tag("email")
public class CmmnMailTaskTest extends FlowableCmmnTestCase {

    protected static GreenMail greenMail;

    @BeforeClass
    public static void setupGreenMail() throws Exception {
        int counter = 0;
        boolean serverUpAndRunning = false;
        while (!serverUpAndRunning && counter++ < 11) {
            greenMail = new GreenMail(new ServerSetup(5025, "localhost", ServerSetup.PROTOCOL_SMTP));

            try {
                greenMail.start();
                serverUpAndRunning = true;
            } catch (RuntimeException e) { // Fix for slow port-closing Jenkins
                if (e.getMessage().toLowerCase().contains("bindexception")) {
                    Thread.sleep(250L);
                }
            }
        }
    }

    @Before
    public void resetMessages() {
        greenMail.reset();
    }

    @AfterClass
    public static void stopGreenMail() {
        greenMail.stop();
    }

    @Test
    @CmmnDeployment
    public void testSimpleTextMail() throws Exception {
        cmmnRuntimeService.createCaseInstanceBuilder().caseDefinitionKey("testSimpleTextMail").start();
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello!", "This is a test", "flowable@localhost", Collections.singletonList("test@flowable.org"), null);
        assertThat(message.getContentType()).isEqualTo("text/plain; charset=us-ascii");

    }

    @Test
    @CmmnDeployment(resources = "org/flowable/cmmn/test/task/CmmnMailTaskTest.testSimpleTextMail.cmmn")
    public void testSimpleTextMailCharset() throws Exception {
        Charset originalCharset = cmmnEngineConfiguration.getMailServerDefaultCharset();

        try {
            cmmnEngineConfiguration.setMailServerDefaultCharset(StandardCharsets.UTF_8);
            cmmnRuntimeService.createCaseInstanceBuilder()
                    .caseDefinitionKey("testSimpleTextMail")
                    .start();

            MimeMessage[] messages = greenMail.getReceivedMessages();
            assertThat(messages).hasSize(1);

            MimeMessage message = messages[0];
            assertThat(message.getContentType()).isEqualTo("text/plain; charset=UTF-8");
        } finally {
            cmmnEngineConfiguration.setMailServerDefaultCharset(originalCharset);
        }
    }


    @Test
    @CmmnDeployment
    public void testSimpleTextMailMultipleRecipients() throws MessagingException {
        cmmnRuntimeService.createCaseInstanceBuilder().caseDefinitionKey("testMail").start();

        // 3 recipients == 3 emails in greenMail (one copy per envelope recipient)
        // Each copy has the same TO header containing all 3 recipients
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(3);

        // Verify that each message has all 3 recipients in the TO header
        for (MimeMessage message : messages) {
            Address[] toAddresses = message.getRecipients(MimeMessage.RecipientType.TO);
            assertThat(toAddresses).hasSize(3);
            List<String> recipients = new ArrayList<>();
            for (Address addr : toAddresses) {
                recipients.add(((InternetAddress) addr).getAddress());
            }
            assertThat(recipients)
                    .contains("one@flowable.org", "two@flowable.org", "three@flowable.org");
        }
    }

    @Test
    @CmmnDeployment
    public void testTextMailExpressions() throws MessagingException {
        cmmnRuntimeService.createCaseInstanceBuilder()
            .caseDefinitionKey("testMail")
            .variable("toVar", "to@flowable.org")
            .variable("fromVar", "from@flowable.org")
            .variable("ccVar", "cc@flowable.org")
            .variable("bccVar", "bcc@flowable.org")
            .variable("subjectVar", "Testing")
            .variable("bodyVar", "The test body")
            .start();

        // Email sent to: TO=to@flowable.org, CC=cc@flowable.org, BCC=bcc@flowable.org
        // GreenMail receives 3 copies (one per envelope recipient)
        // Each copy has same headers: TO=to@flowable.org, CC=cc@flowable.org (BCC is not in headers)
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(3);

        assertEmailSend(messages[0], false, "Hello Testing", "The test body",
            "from@flowable.org",
            Collections.singletonList("to@flowable.org"),
            Collections.singletonList("cc@flowable.org"));

        // All 3 messages should have the same FROM and same TO/CC headers
        for (MimeMessage message : messages) {
            assertThat(getFrom(message)).isEqualTo("from@flowable.org");
            Address[] toAddresses = message.getRecipients(MimeMessage.RecipientType.TO);
            assertThat(toAddresses).hasSize(1);
            assertThat(((InternetAddress) toAddresses[0]).getAddress()).isEqualTo("to@flowable.org");
            Address[] ccAddresses = message.getRecipients(MimeMessage.RecipientType.CC);
            assertThat(ccAddresses).hasSize(1);
            assertThat(((InternetAddress) ccAddresses[0]).getAddress()).isEqualTo("cc@flowable.org");
        }

    }

    @Test
    @CmmnDeployment(resources = "org/flowable/cmmn/test/task/CmmnMailTaskTest.testTextMailExpressions.cmmn")
    public void testDynamicRecipientsStringList() throws MessagingException {
        String recipients = "flowable@localhost, misspiggy@flowable.org";
        testDynamicRecipientsInternal(recipients);
    }

    @Test
    @CmmnDeployment(resources = "org/flowable/cmmn/test/task/CmmnMailTaskTest.testTextMailExpressions.cmmn")
    public void testDynamicRecipientsArrayList() throws MessagingException {
        List<String> recipients = Arrays.asList("flowable@localhost", "misspiggy@flowable.org");
        testDynamicRecipientsInternal(recipients);
    }

    @Test
    @CmmnDeployment(resources = "org/flowable/cmmn/test/task/CmmnMailTaskTest.testTextMailExpressions.cmmn")
    public void testDynamicRecipientsArrayNode() throws MessagingException {
        ArrayNode recipients = new ObjectMapper().createArrayNode().add("flowable@localhost").add("misspiggy@flowable.org");
        testDynamicRecipientsInternal(recipients);
    }

    private void testDynamicRecipientsInternal(Object recipients) throws MessagingException {
        cmmnRuntimeService.createCaseInstanceBuilder()
                .caseDefinitionKey("testMail")
                .variable("toVar", recipients)
                .variable("fromVar", "from@flowable.org")
                .variable("ccVar", recipients)
                .variable("bccVar", recipients)
                .variable("subjectVar", "Testing")
                .variable("bodyVar", "The test body")
                .start();
        MimeMessage[] messages = greenMail.getReceivedMessages();
        MimeMessage mimeMessage = messages[0];
        assertThat(mimeMessage.getHeader("To", null)).isEqualTo("flowable@localhost, misspiggy@flowable.org");
        assertThat(mimeMessage.getHeader("Cc", null)).isEqualTo("flowable@localhost, misspiggy@flowable.org");

    }

    @Test
    @CmmnDeployment
    public void testCcBccWithoutTo() throws MessagingException {
        cmmnRuntimeService.createCaseInstanceBuilder()
            .caseDefinitionKey("testCcBccWithoutToMail")
            .start();

        // Email sent to: CC=cc@flowable.org, BCC=bcc@flowable.org (no TO)
        // GreenMail receives 2 messages (one per envelope recipient)
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(2);

        // Find the message with CC header (not BCC)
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
        assertEmailSend(ccMessage, false, "Hello!", "This is a test",
            "flowable@localhost",
            null,
            Collections.singletonList("cc@flowable.org"));

        // Verify the BCC email (no visible recipients in headers except CC which is also null for BCC)
        assertThat(bccMessage).isNotNull();
        assertThat(getFrom(bccMessage)).isEqualTo("flowable@localhost");

    }

    @Test
    @CmmnDeployment
    public void testHtmlMailWithFileAttachment() throws Exception {
        cmmnRuntimeService.createCaseInstanceBuilder()
            .caseDefinitionKey("testMail")
            .variable("attachmentsBean", new TestAttachmentBean())
            .variable("gender", "male")
            .start();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        MimeMessage message = messages[0];

        assertEmailSend(message, true, "Hello", "Mr. <b>Kermit</b>", "test@flowable.org", Collections.singletonList("test@flowable.org"), null);

        MimeMultipart mm = (MimeMultipart) message.getContent();
        assertThat(mm.getCount()).isEqualTo(2);
        String attachmentFileName = mm.getBodyPart(1).getDataHandler().getName();
        assertThat(attachmentFileName).isEqualTo(new TestAttachmentBean().getFile().getName());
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

    private void assertEmailSend(MimeMessage mimeMessage, boolean htmlMail, String subject, String message, String from,
            List<String> to, List<String> cc) {
        try {
            if (htmlMail) {
                assertThat(mimeMessage.getContentType()).contains("multipart/mixed");
            } else {
                assertThat(mimeMessage.getContentType()).contains("text/plain");
            }

            assertThat(mimeMessage.getHeader("Subject", null)).isEqualTo(subject);
            assertThat(mimeMessage.getHeader("From", null)).isEqualTo(from);
            assertThat(getMessage(mimeMessage).contains(message));

            if (to != null) {
                for (String t : to) {
                    assertThat(mimeMessage.getHeader("To", null).contains(t));
                }
            }

            if (cc != null) {
                for (String c : cc) {
                    assertThat(mimeMessage.getHeader("Cc", null).contains(c));
                }
            }

        } catch (MessagingException e) {
            fail(e.getMessage());
        }

    }

    protected String getMessage(MimeMessage mimeMessage) {
        try {
            DataHandler dataHandler = mimeMessage.getDataHandler();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            dataHandler.writeTo(baos);
            baos.flush();
            return baos.toString();
        } catch (Exception e) {
            throw new RuntimeException("Couldn't get message", e);
        }
    }

    public static class TestAttachmentBean implements Serializable {
        public File getFile() {
            String fileName = "src/test/resources/org/flowable/cmmn/test/task/CmmnMailTaskTest.testTextMailExpressions.cmmn";
            File file = new File(fileName);
            Validate.isTrue(file.exists(), "file <" + fileName + "> does not exist ");
            return file;
        }
    }

}
