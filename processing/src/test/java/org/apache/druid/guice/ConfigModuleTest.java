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

import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

public class ConfigModuleTest
{
  @Test
  public void testBuildValidatorFactoryUsesReflectionAccessorWhenConfigured() throws Exception
  {
    final String previous = System.getProperty(ConfigModule.REFLECTION_ACCESSOR_PROPERTY);
    System.setProperty(ConfigModule.REFLECTION_ACCESSOR_PROPERTY, "true");
    try (final ValidatorFactory factory = ConfigModule.buildValidatorFactory()) {
      final Field javaBeanHelperField = factory.getClass().getDeclaredField("javaBeanHelper");
      javaBeanHelperField.setAccessible(true);
      final Object javaBeanHelper = javaBeanHelperField.get(factory);
      final Object accessorFactory = javaBeanHelper.getClass().getMethod("getAccessorFactory").invoke(javaBeanHelper);
      Assertions.assertEquals(
          "org.hibernate.accessor.reflection.impl.ReflectionAccessorFactory",
          accessorFactory.getClass().getName()
      );

      final Validator validator = factory.getValidator();
      Assertions.assertTrue(validator.validate(new SampleConfig("ok", 1)).isEmpty());
      Assertions.assertEquals(2, validator.validate(new SampleConfig(null, 0)).size());
    }
    finally {
      if (previous == null) {
        System.clearProperty(ConfigModule.REFLECTION_ACCESSOR_PROPERTY);
      } else {
        System.setProperty(ConfigModule.REFLECTION_ACCESSOR_PROPERTY, previous);
      }
    }
  }

  private static final class SampleConfig
  {
    @NotNull
    private final String name;

    @Min(1)
    private final int count;

    private SampleConfig(final String name, final int count)
    {
      this.name = name;
      this.count = count;
    }
  }
}
