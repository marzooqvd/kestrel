package com.example.shop;

import java.io.IOException;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class LocalStackConfiguration {
    static final String BUCKET = "shop-media";

    /** Started here so the bucket exists, with the same public-read policy as infra/localstack-init.sh. */
    @Bean
    LocalStackContainer localStackContainer() throws IOException, InterruptedException {
        LocalStackContainer localstack = new LocalStackContainer(DockerImageName.parse("localstack/localstack:4")).withServices("s3");
        localstack.start();
        localstack.execInContainer("awslocal", "s3", "mb", "s3://" + BUCKET);
        localstack.execInContainer("awslocal", "s3api", "put-bucket-policy", "--bucket", BUCKET, "--policy",
                "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":\"s3:GetObject\","
                        + "\"Resource\":\"arn:aws:s3:::" + BUCKET + "/public/*\"}]}");
        return localstack;
    }

    @Bean
    DynamicPropertyRegistrar s3Properties(LocalStackContainer localstack) {
        return registry -> {
            registry.add("app.s3.endpoint", () -> localstack.getEndpoint().toString());
            registry.add("app.s3.public-base-url", () -> localstack.getEndpoint() + "/" + BUCKET + "/public");
            registry.add("app.s3.region", localstack::getRegion);
            registry.add("app.s3.access-key-id", localstack::getAccessKey);
            registry.add("app.s3.secret-access-key", localstack::getSecretKey);
        };
    }
}
