package com.elearn.api.exception;

public class BbbIntegrationException extends RuntimeException {
  private final String bbbMessageKey;

  public BbbIntegrationException(String message) {
    super(message);
    this.bbbMessageKey = null;
  }

  public BbbIntegrationException(String message, Throwable cause) {
    super(message, cause);
    this.bbbMessageKey = null;
  }

  public BbbIntegrationException(String message, String bbbMessageKey) {
    super(message);
    this.bbbMessageKey = bbbMessageKey;
  }

  public String getBbbMessageKey() {
    return bbbMessageKey;
  }

}
