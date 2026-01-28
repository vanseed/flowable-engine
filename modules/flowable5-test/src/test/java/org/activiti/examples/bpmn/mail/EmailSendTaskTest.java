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

package org.activiti.examples.bpmn.mail;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import jakarta.mail.internet.MimeMessage;

import org.activiti.engine.impl.test.PluggableFlowableTestCase;
import org.flowable.engine.test.Deployment;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;

/**
 * @author Joram Barrez
 * @author Falko Menge
 */
public class EmailSendTaskTest extends PluggableFlowableTestCase {

    /* GreenMail is a fake email server for unit testing */
    private GreenMail greenMail;

    @Override
    protected void setUp() throws Exception {
        super.setUp();

        boolean serverUpAndRunning = false;
        while (!serverUpAndRunning) {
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

    @Override
    protected void tearDown() throws Exception {
        greenMail.stop();
        super.tearDown();
    }

    @Deployment
    public void testSendEmail() throws Exception {

        String from = "ordershipping@activiti.org";
        boolean male = true;
        String recipientName = "John Doe";
        String recipient = "johndoe@alfresco.com";
        Date now = new Date();
        String orderId = "123456";

        Map<String, Object> vars = new HashMap<String, Object>();
        vars.put("sender", from);
        vars.put("recipient", recipient);
        vars.put("recipientName", recipientName);
        vars.put("male", male);
        vars.put("now", now);
        vars.put("orderId", orderId);

        runtimeService.startProcessInstanceByKey("sendMailExample", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);

        MimeMessage mimeMessage = messages[0];

        assertEquals("Your order " + orderId + " has been shipped", mimeMessage.getHeader("Subject", null));
        assertEquals(from, mimeMessage.getHeader("From", null));
        assertTrue(mimeMessage.getHeader("To", null).contains(recipient));
    }

}
