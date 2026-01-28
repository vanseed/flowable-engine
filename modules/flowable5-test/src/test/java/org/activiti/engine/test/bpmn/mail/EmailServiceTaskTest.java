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

package org.activiti.engine.test.bpmn.mail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.activation.DataHandler;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import org.activiti.engine.impl.util.CollectionUtil;
import org.flowable.common.engine.api.FlowableException;
import org.flowable.common.engine.impl.history.HistoryLevel;
import org.flowable.engine.repository.DeploymentProperties;
import org.flowable.engine.test.Deployment;

/**
 * @author Joram Barrez
 * @author Tim Stephenson
 */
public class EmailServiceTaskTest extends EmailTestCase {

    @Deployment
    public void testSimpleTextMail() throws Exception {
        String procId = runtimeService.startProcessInstanceByKey("simpleTextOnly").getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost",
                Collections.singletonList("kermit@activiti.org"), null);
        assertProcessEnded(procId);
    }

    public void testSimpleTextMailWhenMultiTenant() throws Exception {
        String tenantId = "myEmailTenant";

        org.flowable.engine.repository.Deployment deployment = repositoryService.createDeployment()
                .addClasspathResource("org/activiti/engine/test/bpmn/mail/EmailSendTaskTest.testSimpleTextMail.bpmn20.xml")
                .tenantId(tenantId)
                .deploymentProperty(DeploymentProperties.DEPLOY_AS_FLOWABLE5_PROCESS_DEFINITION, Boolean.TRUE)
                .deploy();
        String procId = runtimeService.startProcessInstanceByKeyAndTenantId("simpleTextOnly", tenantId).getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "activiti@myTenant.com",
                Collections.singletonList("kermit@activiti.org"), null);
        assertProcessEnded(procId);

        repositoryService.deleteDeployment(deployment.getId(), true);
    }

    public void testSimpleTextMailForNonExistentTenant() throws Exception {
        String tenantId = "nonExistentTenant";

        org.flowable.engine.repository.Deployment deployment = repositoryService.createDeployment().addClasspathResource("org/activiti/engine/test/bpmn/mail/EmailSendTaskTest.testSimpleTextMail.bpmn20.xml")
                .tenantId(tenantId)
                .deploymentProperty(DeploymentProperties.DEPLOY_AS_FLOWABLE5_PROCESS_DEFINITION, Boolean.TRUE)
                .deploy();
        String procId = runtimeService.startProcessInstanceByKeyAndTenantId("simpleTextOnly", tenantId).getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost",
                Collections.singletonList("kermit@activiti.org"), null);
        assertProcessEnded(procId);

        repositoryService.deleteDeployment(deployment.getId(), true);
    }

    @Deployment
    public void testSimpleTextMailMultipleRecipients() throws MessagingException {
        runtimeService.startProcessInstanceByKey("simpleTextOnlyMultipleRecipients");

        // 3 recipients == 3 emails in greenMail (one copy per envelope recipient)
        // Each copy has the same TO header containing all 3 recipients
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(3, messages.length);

        // Verify that each message has all 3 recipients in the TO header
        for (MimeMessage message : messages) {
            Address[] toAddresses = message.getRecipients(MimeMessage.RecipientType.TO);
            assertEquals(3, toAddresses.length);
            List<String> recipients = Arrays.stream(toAddresses)
                    .map(addr -> ((InternetAddress) addr).getAddress())
                    .collect(Collectors.toList());
            assertTrue(recipients.contains("fozzie@activiti.org"));
            assertTrue(recipients.contains("kermit@activiti.org"));
            assertTrue(recipients.contains("mispiggy@activiti.org"));
        }
    }

    @Deployment
    public void testTextMailExpressions() throws Exception {

        String sender = "mispiggy@activiti.org";
        String recipient = "fozziebear@activiti.org";
        String recipientName = "Mr. Fozzie";
        String subject = "Fozzie, you should see this!";

        Map<String, Object> vars = new HashMap<String, Object>();
        vars.put("sender", sender);
        vars.put("recipient", recipient);
        vars.put("recipientName", recipientName);
        vars.put("subject", subject);

        runtimeService.startProcessInstanceByKey("textMailExpressions", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);

        MimeMessage message = messages[0];
        assertEmailSend(message, false, subject, "Hello " + recipientName + ", this is an e-mail",
                sender, Collections.singletonList(recipient), null);
    }

    @Deployment
    public void testCcAndBcc() throws Exception {
        runtimeService.startProcessInstanceByKey("ccAndBcc");

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEmailSend(messages[0], false, "Hello world", "This is the content", "flowable@localhost",
                Collections.singletonList("kermit@activiti.org"), Collections.singletonList("fozzie@activiti.org"));

        // Bcc is not stored in the header (obviously)
        // so the only way to verify the bcc, is that there are three messages send.
        assertEquals(3, messages.length);
    }

    @Deployment
    public void testHtmlMail() throws Exception {
        runtimeService.startProcessInstanceByKey("htmlMail", CollectionUtil.singletonMap("gender", "male"));

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);
        assertEmailSend(messages[0], true, "Test", "Mr. <b>Kermit</b>", "flowable@localhost", Collections.singletonList("kermit@activiti.org"), null);
    }

    @Deployment
    public void testVariableTemplatedMail() throws Exception {
        Map<String, Object> vars = new HashMap<String, Object>();
        vars.put("gender", "male");
        vars.put("html", "<![CDATA[<html><body>Hello ${gender == 'male' ? 'Mr' : 'Ms' }. <b>Kermit</b><body></html>]]");
        runtimeService.startProcessInstanceByKey("variableTemplatedMail", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);
        assertEmailSend(messages[0], true, "Test", "Mr. <b>Kermit</b>", "flowable@localhost", Collections.singletonList("kermit@activiti.org"), null);
    }

    @Deployment
    public void testTextMailWithFileAttachment() throws Exception {
        HashMap<String, Object> vars = new HashMap<String, Object>();
        vars.put("attachmentsBean", new AttachmentsBean());
        runtimeService.startProcessInstanceByKey("textMailWithFileAttachment", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        assertEquals(2, mm.getCount());
        String attachmentFileName = mm.getBodyPart(1).getDataHandler().getName();
        assertEquals(new AttachmentsBean().getFile().getName(), attachmentFileName);
    }

    @Deployment
    public void testTextMailWithFileAttachments() throws Exception {
        HashMap<String, Object> vars = new HashMap<String, Object>();
        vars.put("attachmentsBean", new AttachmentsBean());
        runtimeService.startProcessInstanceByKey("textMailWithFileAttachments", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        File[] files = new AttachmentsBean().getFiles();
        assertEquals(1 + files.length, mm.getCount());
        for (int i = 0; i < files.length; i++) {
            String attachmentFileName = mm.getBodyPart(1 + i).getDataHandler().getName();
            assertEquals(files[i].getName(), attachmentFileName);
        }
    }

    @Deployment
    public void testTextMailWithFileAttachmentsByPath() throws Exception {
        HashMap<String, Object> vars = new HashMap<String, Object>();
        vars.put("attachmentsBean", new AttachmentsBean());
        runtimeService.startProcessInstanceByKey("textMailWithFileAttachmentsByPath", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        File[] files = new AttachmentsBean().getFiles();
        assertEquals(1 + files.length, mm.getCount());
        for (int i = 0; i < files.length; i++) {
            String attachmentFileName = mm.getBodyPart(1 + i).getDataHandler().getName();
            assertEquals(files[i].getName(), attachmentFileName);
        }
    }

    @Deployment
    public void testTextMailWithDataSourceAttachment() throws Exception {
        String fileName = "file-name-to-be-displayed";
        String fileContent = "This is the file content";
        HashMap<String, Object> vars = new HashMap<String, Object>();
        vars.put("attachmentsBean", new AttachmentsBean());
        vars.put("fileContent", fileContent);
        vars.put("fileName", fileName);
        runtimeService.startProcessInstanceByKey("textMailWithDataSourceAttachment", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        assertEquals(2, mm.getCount());
        String attachmentFileName = mm.getBodyPart(1).getDataHandler().getName();
        assertEquals(fileName, attachmentFileName);
    }

    @Deployment
    public void testTextMailWithNotExistingFileAttachment() throws Exception {
        HashMap<String, Object> vars = new HashMap<String, Object>();
        vars.put("attachmentsBean", new AttachmentsBean());
        runtimeService.startProcessInstanceByKey("textMailWithNotExistingFileAttachment", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);
        MimeMessage message = messages[0];
        assertFalse(message.getContent() instanceof MimeMultipart);
    }

    @Deployment
    public void testHtmlMailWithFileAttachment() throws Exception {
        HashMap<String, Object> vars = new HashMap<String, Object>();
        vars.put("attachmentsBean", new AttachmentsBean());
        vars.put("gender", "male");
        runtimeService.startProcessInstanceByKey("htmlMailWithFileAttachment", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);
        MimeMessage message = messages[0];
        MimeMultipart mm = (MimeMultipart) message.getContent();
        assertEquals(2, mm.getCount());
        String attachmentFileName = mm.getBodyPart(1).getDataHandler().getName();
        assertEquals(new AttachmentsBean().getFile().getName(), attachmentFileName);
    }

    @Deployment
    public void testInvalidAddress() throws Exception {
        try {
            runtimeService.startProcessInstanceByKey("invalidAddress").getId();
            fail("An Invalid email address should not execute");
        } catch (FlowableException e) {
            // fine
        } catch (Exception e) {
            fail("Only a FlowableException is expected here but not: " + e);
        }
    }

    @Deployment
    public void testInvalidAddressWithoutException() throws Exception {
        String piId = runtimeService.startProcessInstanceByKey("invalidAddressWithoutException").getId();
        if (processEngineConfiguration.getHistoryLevel().isAtLeast(HistoryLevel.ACTIVITY)) {
            assertNotNull(historyService.createHistoricVariableInstanceQuery().processInstanceId(piId).variableName("emailError").singleResult());
        }
    }

    @Deployment
    public void testInvalidAddressWithoutExceptionVariableName() throws Exception {
        String piId = runtimeService.startProcessInstanceByKey("invalidAddressWithoutException").getId();
        if (processEngineConfiguration.getHistoryLevel().isAtLeast(HistoryLevel.ACTIVITY)) {
            assertNull(historyService.createHistoricVariableInstanceQuery().processInstanceId(piId).variableName("emailError").singleResult());
        }
    }

    // Helper

    public static void assertEmailSend(MimeMessage mimeMessage, boolean htmlMail, String subject, String message,
            String from, List<String> to, List<String> cc) throws IOException {
        try {
            if (htmlMail) {
                assertTrue(mimeMessage.getContentType().contains("multipart/mixed"));
            } else {
                assertTrue(mimeMessage.getContentType().contains("text/plain"));
            }

            assertEquals(subject, mimeMessage.getHeader("Subject", null));
            assertEquals(from, mimeMessage.getHeader("From", null));
            assertTrue(getMessage(mimeMessage).contains(message));

            for (String t : to) {
                assertTrue(mimeMessage.getHeader("To", null).contains(t));
            }

            if (cc != null) {
                for (String c : cc) {
                    assertTrue(mimeMessage.getHeader("Cc", null).contains(c));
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
        return baos.toString();
    }

}
