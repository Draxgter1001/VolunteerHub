package com.taf.volunteerhub;

import org.springframework.boot.SpringApplication;

public class TestVolunteerhubApplication {

	public static void main(String[] args) {
		SpringApplication.from(VolunteerhubApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
