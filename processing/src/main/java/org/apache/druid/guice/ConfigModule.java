/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.druid.guice;

import com.google.common.annotations.VisibleForTesting;
import com.google.inject.Binder;
import com.google.inject.Module;
import jakarta.validation.Configuration;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 */
public class ConfigModule implements Module
{
  static final String REFLECTION_ACCESSOR_PROPERTY = "druid.validation.reflectionAccessor";
  private static final String NATIVE_IMAGE_CODE_PROPERTY = "org.graalvm.nativeimage.imagecode";

  @Override
  public void configure(Binder binder)
  {
    binder.bind(Validator.class).toInstance(buildValidatorFactory().getValidator());
    binder.bind(JsonConfigurator.class).in(LazySingleton.class);
  }

  @VisibleForTesting
  static ValidatorFactory buildValidatorFactory()
  {
    if (useReflectionAccessor()) {
      final Configuration<?> configuration = Validation.byDefaultProvider().configure();
      configureReflectionAccessor(configuration);
      return configuration.buildValidatorFactory();
    }
    return Validation.buildDefaultValidatorFactory();
  }

  private static boolean useReflectionAccessor()
  {
    final String property = System.getProperty(REFLECTION_ACCESSOR_PROPERTY);
    if (property != null) {
      return Boolean.parseBoolean(property);
    }
    return System.getProperty(NATIVE_IMAGE_CODE_PROPERTY) != null;
  }

  /**
   * Hibernate Validator 9.2+ defaults on JDK 24+ to generating hidden accessor classes at run time
   * ({@code ClassFileAccessorFactory}), which GraalVM native images forbid. Switch it to reflection-based accessors
   * without adding a compile-time dependency on Hibernate Validator.
   */
  private static void configureReflectionAccessor(final Configuration<?> configuration)
  {
    try {
      final Class<?> accessorFactoryClass = Class.forName("org.hibernate.accessor.AccessorFactory");
      final Object reflectionAccessorFactory = accessorFactoryClass.getMethod("reflection").invoke(null);
      configuration.getClass()
                   .getMethod("accessorFactory", accessorFactoryClass)
                   .invoke(configuration, reflectionAccessorFactory);
    }
    catch (ReflectiveOperationException e) {
      throw new RuntimeException("Failed to configure reflection AccessorFactory for Hibernate Validator", e);
    }
  }
}
