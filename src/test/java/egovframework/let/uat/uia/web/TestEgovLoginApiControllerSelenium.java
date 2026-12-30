package egovframework.let.uat.uia.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.boot.test.context.SpringBootTest;

@Tag("browser")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
class TestEgovLoginApiControllerSelenium {

	WebDriver driver;

	@BeforeEach
	public void setup() {
		driver = new ChromeDriver();
		driver.manage().window().setSize(new Dimension(1440, 900));
	}

	@AfterEach
	public void tearDown() {
		if (driver != null) {
			driver.quit();
		}
	}

	@Test
	void loginAsAdmin() {
		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));
		driver.get("http://localhost:3000/login");

		wait.until(ExpectedConditions.visibilityOfElementLocated(
				By.cssSelector(".login_box input[title='아이디']"))).sendKeys("admin");
		// README와 초기 데이터에 공개된 샘플 관리자 계정을 사용합니다.
		driver.findElement(By.cssSelector(".login_box input[title='비밀번호']")).sendKeys("Admin@1234");
		wait.until(ExpectedConditions.elementToBeClickable(
				By.cssSelector(".login_box button[type='button']"))).click();

		String userName = wait.until(ExpectedConditions.visibilityOfElementLocated(
				By.cssSelector(".user_info .person"))).getText();
		assertEquals("관리자", userName, "로그인 실패");
	}
}