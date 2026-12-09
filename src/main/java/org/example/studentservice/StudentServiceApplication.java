package org.example.studentservice;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.live_class_backend.commons.pagination.EnablePagination;

@SpringBootApplication
@EnableScheduling
@EnablePagination
public class StudentServiceApplication {

    public static void main(String[] args) {
        // Store and compare all times in UTC, independent of the machine's zone. This also avoids Postgres
        // rejecting legacy zone names such as "Asia/Calcutta" sent by Windows JVMs.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(StudentServiceApplication.class, args);
    }
}
