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

import org.activiti.engine.impl.test.PluggableFlowableTestCase;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;

/**
 * @author Joram Barrez
 */
public abstract class EmailTestCase extends PluggableFlowableTestCase {

    protected GreenMail greenMail;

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

        // Set up users for SMTP authentication in multi-tenant tests
        greenMail.setUser("activiti@myTenant.com", "activiti@myTenant.com", "password");
    }

    @Override
    protected void tearDown() throws Exception {
        greenMail.stop();

        // Fix for slow Jenkins
        Thread.sleep(250L);

        super.tearDown();
    }

}
