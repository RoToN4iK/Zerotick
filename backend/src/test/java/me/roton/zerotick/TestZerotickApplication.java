package me.roton.zerotick;

import org.springframework.boot.SpringApplication;

public class TestZerotickApplication {

	public static void main(String[] args) {
		SpringApplication.from(ZerotickApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
