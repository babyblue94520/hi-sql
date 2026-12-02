package pers.clare.hisql.repository;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanDefinitionHolder;
import org.springframework.beans.factory.config.ConstructorArgumentValues;
import org.springframework.beans.factory.support.AbstractBeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.GenericBeanDefinition;
import org.springframework.context.annotation.AnnotationConfigUtils;
import org.springframework.context.annotation.ClassPathBeanDefinitionScanner;
import org.springframework.core.annotation.AnnotationAttributes;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.stereotype.Repository;

import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Log4j2
public class SQLRepositoryScanner extends ClassPathBeanDefinitionScanner {
    private static final Set<String> repositoryNameSet = new HashSet<>();
    private static final Set<Class<?>> repositoryClassSet = new HashSet<>();

    static {
        repositoryNameSet.add(SQLRepository.class.getName());
        repositoryNameSet.add(SQLCrudRepository.class.getName());
        repositoryClassSet.add(SQLRepository.class);
        repositoryClassSet.add(SQLCrudRepository.class);
    }

    private final ClassLoader classLoader;
    private final AnnotationAttributes annotationAttributes;

    private final String serviceName;

    public SQLRepositoryScanner(
            BeanDefinitionRegistry registry
            , ClassLoader classLoader
            , AnnotationAttributes annotationAttributes
            , String serviceName
    ) {
        super(registry);
        this.classLoader = classLoader;
        this.annotationAttributes = annotationAttributes;
        this.serviceName = serviceName;
    }

    public void registerFilters() {
        addIncludeFilter(new AssignableTypeFilter(SQLRepository.class));
    }

    @Override
    public Set<BeanDefinitionHolder> doScan(String... basePackages) {
        Set<BeanDefinitionHolder> beanDefinitions = super.doScan(basePackages);
        if (beanDefinitions.isEmpty()) {
            log.warn("No SQLRepository was found in '{}' package. Please check your configuration.", Arrays.toString(basePackages));
        } else {
            try {
                processBeanDefinitions(beanDefinitions);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        return beanDefinitions;
    }

    @Override
    protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
        if (repositoryNameSet.contains(beanDefinition.getBeanClassName())) return false;

        AnnotationMetadata annotationMetadata = beanDefinition.getMetadata();
        if (!isRepository(annotationMetadata)) return false;

        String[] interfaceNames = annotationMetadata.getInterfaceNames();
        try {
            for (String interfaceName : interfaceNames) {
                if (repositoryNameSet.contains(interfaceName)) return true;
                if (isCandidateInterfaces(this.classLoader.loadClass(interfaceName))) return true;
            }
        } catch (ClassNotFoundException e) {
            log.error(e);
        }
        return false;
    }

    private boolean isRepository(AnnotationMetadata annotationMetadata) {
        for (MergedAnnotation<Annotation> annotation : annotationMetadata.getAnnotations()) {
            if (Objects.equals(Repository.class.getName(), annotation.getType().getName())) return true;
        }
        return false;
    }

    private boolean isCandidateInterfaces(Class<?> clazz) {
        Class<?>[] interfaces = clazz.getInterfaces();
        for (Class<?> anInterface : interfaces) {
            if (repositoryClassSet.contains(anInterface)) return true;
            if (isCandidateInterfaces(anInterface)) return true;
        }
        return false;
    }

    @Override
    public Set<BeanDefinition> findCandidateComponents(String basePackage) {
        Set<BeanDefinition> candidates = super.findCandidateComponents(basePackage);
        for (BeanDefinition candidate : candidates) {
            if (candidate instanceof AnnotatedBeanDefinition) {
                AnnotationConfigUtils.processCommonDefinitionAnnotations((AnnotatedBeanDefinition) candidate);
            }
        }
        return candidates;
    }

    private void processBeanDefinitions(Set<BeanDefinitionHolder> beanDefinitions) {

        GenericBeanDefinition definition;
        Class<? extends SQLRepositoryFactoryBean> factoryBeanClass = annotationAttributes.getClass("factoryBean");
        for (BeanDefinitionHolder holder : beanDefinitions) {
            definition = (GenericBeanDefinition) holder.getBeanDefinition();
            String beanClassName = definition.getBeanClassName();
            log.debug("Creating SQLRepositoryFactoryBean with name '{}' and '{}' interface", holder.getBeanName(), beanClassName);
            if (beanClassName == null) {
                log.error("beanClassName is null.");
            } else {
                try {
                    Class<?> clazz = this.classLoader.loadClass(beanClassName);
                    definition.setAttribute(FactoryBean.OBJECT_TYPE_ATTRIBUTE, clazz);
                    ConstructorArgumentValues constructorArgumentValues = definition.getConstructorArgumentValues();
                    constructorArgumentValues.addGenericArgumentValue(clazz);
                    constructorArgumentValues.addGenericArgumentValue(serviceName);
                    definition.setBeanClass(factoryBeanClass);
                    definition.setAutowireMode(AbstractBeanDefinition.AUTOWIRE_BY_TYPE);
                } catch (ClassNotFoundException e) {
                    log.error(e);
                }
            }
        }
    }
}
