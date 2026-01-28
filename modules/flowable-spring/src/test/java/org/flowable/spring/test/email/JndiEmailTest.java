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
package org.flowable.spring.test.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.mail.NoSuchProviderException;
import jakarta.mail.Provider;
import jakarta.mail.Provider.Type;
import jakarta.mail.Session;
import javax.naming.Binding;
import javax.naming.Context;
import javax.naming.Name;
import javax.naming.NameClassPair;
import javax.naming.NameParser;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.spi.InitialContextFactory;
import javax.naming.spi.NamingManager;

import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.engine.test.Deployment;
import org.flowable.spring.impl.test.SpringFlowableTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.test.context.ContextConfiguration;

@ContextConfiguration("classpath:org/flowable/spring/test/email/jndiEmailConfiguaration-context.xml")
public class JndiEmailTest extends SpringFlowableTestCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(JndiEmailTest.class);

    private static final Map<String, Object> JNDI_BINDINGS = new ConcurrentHashMap<>();

    @BeforeEach
    public void setUp() {
        Properties props = new Properties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.provider.class", MockEmailTransport.class.getName());
        props.put("mail.smtp.class", MockEmailTransport.class.getName());
        props.put("mail.smtp.provider.vendor", "test");
        props.put("mail.smtp.provider.version", "0.0.0");

        Provider provider = new Provider(Type.TRANSPORT, "smtp", MockEmailTransport.class.getName(), "test", "1.0");
        Session mailSession = Session.getDefaultInstance(props);
        try {
            mailSession.setProvider(provider);
            JNDI_BINDINGS.put("java:comp/env/Session", mailSession);

            if (!NamingManager.hasInitialContextFactoryBuilder()) {
                NamingManager.setInitialContextFactoryBuilder(env -> new SimpleJndiContextFactory());
            }
        } catch (NoSuchProviderException e) {
            LOGGER.error("provider error in email setup", e);
        } catch (NamingException e) {
            LOGGER.error("Naming error in email setup", e);
        } catch (IllegalStateException e) {
            // InitialContextFactoryBuilder already set, ignore
            LOGGER.debug("InitialContextFactoryBuilder already set");
        }
    }

    /**
     * Simple JNDI context factory for testing purposes.
     * Replaces Spring's SimpleNamingContextBuilder which was removed in Spring Framework 6.
     */
    public static class SimpleJndiContextFactory implements InitialContextFactory {
        @Override
        public Context getInitialContext(Hashtable<?, ?> environment) throws NamingException {
            return new SimpleJndiContext();
        }
    }

    /**
     * Simple JNDI context implementation for testing.
     */
    private static class SimpleJndiContext implements Context {
        private final String prefix;

        public SimpleJndiContext() {
            this.prefix = "";
        }

        public SimpleJndiContext(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Object lookup(Name name) throws NamingException {
            return lookup(name.toString());
        }

        @Override
        public Object lookup(String name) throws NamingException {
            String fullName = prefix.isEmpty() ? name : prefix + "/" + name;

            // Check for direct binding
            Object result = JNDI_BINDINGS.get(fullName);
            if (result != null) {
                return result;
            }

            // Check if this is a subcontext prefix (e.g., "java:comp/env")
            String subcontextPrefix = fullName.endsWith("/") ? fullName : fullName + "/";
            for (String key : JNDI_BINDINGS.keySet()) {
                if (key.startsWith(subcontextPrefix)) {
                    // Return a subcontext for this prefix
                    return new SimpleJndiContext(fullName);
                }
            }

            throw new NamingException("Name not found: " + fullName);
        }

        @Override
        public void bind(Name name, Object obj) throws NamingException {
            bind(name.toString(), obj);
        }

        @Override
        public void bind(String name, Object obj) throws NamingException {
            JNDI_BINDINGS.put(name, obj);
        }

        @Override
        public void rebind(Name name, Object obj) throws NamingException {
            rebind(name.toString(), obj);
        }

        @Override
        public void rebind(String name, Object obj) throws NamingException {
            JNDI_BINDINGS.put(name, obj);
        }

        @Override
        public void unbind(Name name) throws NamingException {
            unbind(name.toString());
        }

        @Override
        public void unbind(String name) throws NamingException {
            JNDI_BINDINGS.remove(name);
        }

        @Override public void rename(Name oldName, Name newName) throws NamingException { }
        @Override public void rename(String oldName, String newName) throws NamingException { }
        @Override public NamingEnumeration<NameClassPair> list(Name name) throws NamingException { return null; }
        @Override public NamingEnumeration<NameClassPair> list(String name) throws NamingException { return null; }
        @Override public NamingEnumeration<Binding> listBindings(Name name) throws NamingException { return null; }
        @Override public NamingEnumeration<Binding> listBindings(String name) throws NamingException { return null; }
        @Override public void destroySubcontext(Name name) throws NamingException { }
        @Override public void destroySubcontext(String name) throws NamingException { }
        @Override public Context createSubcontext(Name name) throws NamingException { return null; }
        @Override public Context createSubcontext(String name) throws NamingException { return null; }
        @Override public Object lookupLink(Name name) throws NamingException { return null; }
        @Override public Object lookupLink(String name) throws NamingException { return null; }
        @Override public NameParser getNameParser(Name name) throws NamingException { return null; }
        @Override public NameParser getNameParser(String name) throws NamingException { return null; }
        @Override public Name composeName(Name name, Name prefix) throws NamingException { return null; }
        @Override public String composeName(String name, String prefix) throws NamingException { return null; }
        @Override public Object addToEnvironment(String propName, Object propVal) throws NamingException { return null; }
        @Override public Object removeFromEnvironment(String propName) throws NamingException { return null; }
        @Override public Hashtable<?, ?> getEnvironment() throws NamingException { return null; }
        @Override public void close() throws NamingException { }
        @Override public String getNameInNamespace() throws NamingException { return null; }
    }

    @Test
    @Deployment(resources = { "org/flowable/spring/test/email/EmailTaskUsingJndi.bpmn20.xml" })
    public void testEmailUsingJndi() {
        Map<String, Object> variables = new HashMap<>();
        ProcessInstance processInstance = runtimeService.startProcessInstanceByKey("EmailJndiProcess", variables);
        assertThat(runtimeService.createProcessInstanceQuery().processInstanceId(processInstance.getId()).count()).isZero();
    }
}
