package com.github.siom79.jopenapicmp;


import com.github.siom79.jopenapicmp.configuration.Version;
import org.apache.maven.plugin.testing.MojoRule;
import org.apache.maven.plugin.testing.WithoutMojo;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.lang.reflect.Field;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class JOpenApiCmpMojoTest
{
    @Rule
    public MojoRule rule = new MojoRule()
    {
        @Override
        protected void before() throws Throwable
        {
        }

        @Override
        protected void after()
        {
        }
    };

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    /**
     * @throws Exception if any
     */
    @Test
    public void testSomething()
            throws Exception
    {


    }

    /** Do not need the MojoRule. */
    @WithoutMojo
    @Test
    public void testSomethingWhichDoesNotNeedTheMojoAndProbablyShouldBeExtractedIntoANewClassOfItsOwn()
    {
        assertTrue( true );
    }

    @WithoutMojo
    @Test
    public void writesHtmlReportUnlessSkipped() throws Exception
    {
        assertTrue( new File( execute( false ), "jopenapicmp.html" ).isFile() );
        File skipped = execute( true );
        assertFalse( new File( skipped, "jopenapicmp.html" ).exists() );
        assertTrue( new File( skipped, "jasyncapicmp.txt" ).isFile() );
    }

    private File execute( boolean skipHtmlReport ) throws Exception
    {
        File outputDirectory = temporaryFolder.newFolder();
        JOpenApiCmpMojo mojo = new JOpenApiCmpMojo();
        set( mojo, "oldVersion", version( "old_2.6.0.yaml" ) );
        set( mojo, "newVersion", version( "new_2.6.0.yaml" ) );
        set( mojo, "outputDirectory", outputDirectory );
        set( mojo, "skipHtmlReport", skipHtmlReport );
        mojo.execute();
        return outputDirectory;
    }

    private static Version version( String file ) throws Exception
    {
        Version version = new Version();
        set( version, "file", new File( "src/it/simple-it", file ) );
        return version;
    }

    private static void set( Object target, String name, Object value ) throws Exception
    {
        Field field = target.getClass().getDeclaredField( name );
        field.setAccessible( true );
        field.set( target, value );
    }

}
