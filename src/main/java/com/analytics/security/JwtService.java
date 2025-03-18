package com.analytics.security;

import com.analytics.config.AnalyticsOAuth2Properties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

	private final AnalyticsOAuth2Properties properties;
	private byte[] secretBytes;

	public JwtService(AnalyticsOAuth2Properties properties) {
		this.properties = properties;
	}

	@PostConstruct
	void validateSecret() {
		if (!properties.isEnabled()) {
			return;
		}
		String secret = properties.getJwtSigningSecret();
		if (secret == null || secret.length() < 32) {
			throw new IllegalStateException(
					"analytics.oauth2.jwt-signing-secret must be at least 32 characters when OAuth is enabled");
		}
		this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
	}

	public String createToken(String subject, Map<String, Object> extraClaims) {
		if (secretBytes == null) {
			this.secretBytes = properties.getJwtSigningSecret().getBytes(StandardCharsets.UTF_8);
		}
		Instant now = Instant.now();
		Instant exp = now.plus(properties.getJwtTtl());
		JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
				.subject(subject)
				.issuer(properties.getIssuer())
				.issueTime(Date.from(now))
				.expirationTime(Date.from(exp));
		if (extraClaims != null) {
			extraClaims.forEach(builder::claim);
		}
		JWTClaimsSet claims = builder.build();
		try {
			SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
			jwt.sign(new MACSigner(secretBytes));
			return jwt.serialize();
		} catch (Exception e) {
			throw new IllegalStateException("Failed to sign JWT", e);
		}
	}

	public JWTClaimsSet parseAndVerify(String token) throws java.text.ParseException {
		if (secretBytes == null && properties.getJwtSigningSecret() != null) {
			this.secretBytes = properties.getJwtSigningSecret().getBytes(StandardCharsets.UTF_8);
		}
		SignedJWT sjwt = SignedJWT.parse(token);
		try {
			if (!sjwt.verify(new MACVerifier(secretBytes))) {
				throw new SecurityException("Invalid JWT signature");
			}
		} catch (Exception e) {
			throw new SecurityException("JWT verification failed", e);
		}
		JWTClaimsSet claims = sjwt.getJWTClaimsSet();
		Date exp = claims.getExpirationTime();
		if (exp != null && exp.before(new Date())) {
			throw new SecurityException("JWT expired");
		}
		String iss = claims.getIssuer();
		if (iss == null || !iss.equals(properties.getIssuer())) {
			throw new SecurityException("Invalid JWT issuer");
		}
		return claims;
	}
}
