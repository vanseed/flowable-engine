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

package org.flowable.examples.bpmn.mail;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import jakarta.mail.internet.MimeMessage;

import org.flowable.engine.impl.test.PluggableFlowableTestCase;
import org.flowable.engine.test.Deployment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;

/**
 * @author Joram Barrez
 * @author Falko Menge
 * @author Simon Amport
 */
@Tag("email")
public class EmailSendTaskTest extends PluggableFlowableTestCase {

    /* GreenMail is a fake email server for unit testing */
    private GreenMail greenMail;

    @BeforeEach
    protected void setUp() throws Exception {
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

    @AfterEach
    protected void tearDown() throws Exception {
        greenMail.stop();
    }

    @Test
    @Deployment
    public void testSendEmail() throws Exception {

        String from = "ordershipping@flowable.org";
        boolean male = true;
        String recipientName = "John Doe";
        String recipient = "johndoe@flowable.com";
        Date now = new Date();
        String orderId = "123456";

        Map<String, Object> vars = new HashMap<>();
        vars.put("sender", from);
        vars.put("recipient", recipient);
        vars.put("recipientName", recipientName);
        vars.put("male", male);
        vars.put("now", now);
        vars.put("orderId", orderId);

        runtimeService.startProcessInstanceByKey("sendMailExample", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage mimeMessage = messages[0];

        assertThat(mimeMessage.getHeader("Subject", null)).isEqualTo("Your order " + orderId + " has been shipped");
        assertThat(mimeMessage.getHeader("From", null)).isEqualTo(from);
        assertThat(mimeMessage.getHeader("To", null)).contains(recipient);
    }

    @Test
    @Deployment
    public void testSendEmailWithStaticHeader() throws Exception {

        String from = "ordershipping@flowable.org";
        String recipient = "johndoe@flowable.com";

        Map<String, Object> vars = new HashMap<>();
        vars.put("sender", from);
        vars.put("recipient", recipient);

        runtimeService.startProcessInstanceByKey("sendMailWithStaticHeaderExample", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage mimeMessage = messages[0];

        assertThat(mimeMessage.getHeader("From", null)).isEqualTo(from);
        assertThat(mimeMessage.getHeader("To", null)).contains(recipient);
        assertThat(mimeMessage.getHeader("X-Attribute1", null)).isEqualTo("value1");
        assertThat(mimeMessage.getHeader("X-Attribute2", null)).isEqualTo("value2");
        assertThat(mimeMessage.getHeader("X-Attribute3", null)).isEqualTo("value3");
    }

    @Test
    @Deployment
    public void testSendEmailWithVariableHeader() throws Exception {

        String from = "ordershipping@flowable.org";
        String recipient = "johndoe@flowable.com";
        String headers = "X-Attribute1: value1\n"
            + "X-Attribute2: value2\n"
            + "X-Attribute3: value3";

        Map<String, Object> vars = new HashMap<>();
        vars.put("sender", from);
        vars.put("recipient", recipient);
        vars.put("headers", headers);

        runtimeService.startProcessInstanceByKey("sendMailWithVariableHeaderExample", vars);

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);

        MimeMessage mimeMessage = messages[0];

        assertThat(mimeMessage.getHeader("From", null)).isEqualTo(from);
        assertThat(mimeMessage.getHeader("To", null)).contains(recipient);
        assertThat(mimeMessage.getHeader("X-Attribute1", null)).isEqualTo("value1");
        assertThat(mimeMessage.getHeader("X-Attribute2", null)).isEqualTo("value2");
        assertThat(mimeMessage.getHeader("X-Attribute3", null)).isEqualTo("value3");
    }

}
