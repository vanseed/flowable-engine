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
package org.flowable.ui.task.conf;

import org.flowable.ui.common.properties.FlowableRestAppProperties;
import org.flowable.ui.common.security.ApiHttpSecurityCustomizer;
import org.flowable.ui.common.security.DefaultApiHttpSecurityCustomizer;
import org.flowable.ui.common.security.DefaultPrivileges;
import org.flowable.ui.common.security.SecurityConstants;
import org.flowable.ui.task.properties.FlowableTaskAppProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Based on http://docs.spring.io/spring-security/site/docs/3.2.x/reference/htmlsingle/#multiple-httpsecurity
 *
 * @author Joram Barrez
 * @author Tijs Rademakers
 * @author Filip Hrisafov
 */
@Configuration(proxyBeanMethods = false)
public class TaskSecurityConfiguration {

    //
    // BASIC AUTH
    //

    @Bean
    @Order(SecurityConstants.TASK_API_SECURITY_ORDER)
    public SecurityFilterChain taskApiSecurityFilterChain(
            HttpSecurity http,
            FlowableRestAppProperties restAppProperties,
            FlowableTaskAppProperties taskAppProperties,
            ObjectProvider<ApiHttpSecurityCustomizer> apiHttpSecurityCustomizerProvider) throws Exception {

        // Create explicit AntPathRequestMatcher for REST API paths
        // Using AntPathRequestMatcher directly to avoid Spring MVC path matching issues
        RequestMatcher restApiMatcher = new OrRequestMatcher(
                new AntPathRequestMatcher("/process-api/**"),
                new AntPathRequestMatcher("/cmmn-api/**"),
                new AntPathRequestMatcher("/dmn-api/**"),
                new AntPathRequestMatcher("/form-api/**"),
                new AntPathRequestMatcher("/content-api/**"),
                new AntPathRequestMatcher("/app-api/**"),
                new AntPathRequestMatcher("/idm-api/**"),
                new AntPathRequestMatcher("/event-api/**"),
                new AntPathRequestMatcher("/external-job-api/**")
        );

        http.securityMatcher(restApiMatcher)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(AbstractHttpConfigurer::disable);

        if (taskAppProperties.isRestEnabled()) {

            if (restAppProperties.isVerifyRestApiPrivilege()) {
                http.authorizeHttpRequests(auth -> auth.anyRequest().hasAuthority(DefaultPrivileges.ACCESS_REST_API));
            } else {
                http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated());
            }

            ApiHttpSecurityCustomizer apiHttpSecurityCustomizer = apiHttpSecurityCustomizerProvider
                    .getIfAvailable(DefaultApiHttpSecurityCustomizer::new);
            apiHttpSecurityCustomizer.customize(http);

        } else {
            http.authorizeHttpRequests(auth -> auth.anyRequest().denyAll());
        }

        return http.build();
    }

}
