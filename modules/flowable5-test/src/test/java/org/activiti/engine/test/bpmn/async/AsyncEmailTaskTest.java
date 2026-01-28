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
package org.activiti.engine.test.bpmn.async;

import java.util.Collections;

import jakarta.mail.internet.MimeMessage;

import org.activiti.engine.test.bpmn.mail.EmailServiceTaskTest;
import org.activiti.engine.test.bpmn.mail.EmailTestCase;
import org.flowable.engine.test.Deployment;

/**
 *
 *
 * @author Daniel Meyer
 */
public class AsyncEmailTaskTest extends EmailTestCase {

    @Deployment
    public void testSimpleTextMail() throws Exception {
        String procId = runtimeService.startProcessInstanceByKey("simpleTextOnly").getId();

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(0, messages.length);

        waitForJobExecutorToProcessAllJobs(7000L, 25L);

        messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);

        MimeMessage message = messages[0];
        EmailServiceTaskTest.assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost",
                Collections.singletonList("kermit@activiti.org"), null);
        assertProcessEnded(procId);
    }

    @Deployment
    public void testSimpleTextMailSendTask() throws Exception {
        runtimeService.startProcessInstanceByKey("simpleTextOnly");

        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertEquals(0, messages.length);

        waitForJobExecutorToProcessAllJobs(7000L, 25L);

        messages = greenMail.getReceivedMessages();
        assertEquals(1, messages.length);

        MimeMessage message = messages[0];
        EmailServiceTaskTest.assertEmailSend(message, false, "Hello Kermit!", "This a text only e-mail.", "flowable@localhost",
                Collections.singletonList("kermit@activiti.org"), null);
    }

}
