package com.github.siom79.jopenapicmp;


import com.github.siom79.jopenapicmp.configuration.Version;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.testing.MojoRule;
import org.apache.maven.plugin.testing.WithoutMojo;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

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

    @WithoutMojo
    @Test
    public void failsOnIncompatibleChanges() throws Exception
    {
        File oldFile = write( "{openapi: 3.0.0, paths: {/a: {get: {operationId: a}}, /b: {get: {operationId: b}}}}" );
        File newFile = write( "{openapi: 3.0.0, paths: {/a: {get: {operationId: a}}}}" );
        File outputDirectory = temporaryFolder.newFolder();

        mojo( newFile, oldFile, outputDirectory, true ).execute();
        mojo( oldFile, newFile, outputDirectory, false ).execute();
        try
        {
            mojo( oldFile, newFile, outputDirectory, true ).execute();
            fail( "Expected a failure of the build" );
        }
        catch ( MojoFailureException e )
        {
            assertTrue( e.getMessage().contains( "PATH_REMOVED" ) );
        }
        assertTrue( new File( outputDirectory, "jopenapicmp.html" ).isFile() );
    }

    private File write( String content ) throws Exception
    {
        // a leading comment, as a leading brace is detected as JSON
        return Files.write( temporaryFolder.newFile().toPath(), ( "# yaml\n" + content ).getBytes( StandardCharsets.UTF_8 ) ).toFile();
    }

    private static JOpenApiCmpMojo mojo( File oldFile, File newFile, File outputDirectory, boolean failOnIncompatible ) throws Exception
    {
        JOpenApiCmpMojo mojo = new JOpenApiCmpMojo();
        set( mojo, "oldVersion", version( oldFile ) );
        set( mojo, "newVersion", version( newFile ) );
        set( mojo, "outputDirectory", outputDirectory );
        set( mojo, "failOnIncompatible", failOnIncompatible );
        return mojo;
    }

    private File execute( boolean skipHtmlReport ) throws Exception
    {
        File outputDirectory = temporaryFolder.newFolder();
        JOpenApiCmpMojo mojo = mojo( new File( "src/it/simple-it", "old_2.6.0.yaml" ), new File( "src/it/simple-it", "new_2.6.0.yaml" ), outputDirectory, false );
        set( mojo, "skipHtmlReport", skipHtmlReport );
        mojo.execute();
        return outputDirectory;
    }

    private static Version version( File file ) throws Exception
    {
        Version version = new Version();
        set( version, "file", file );
        return version;
    }

    private static void set( Object target, String name, Object value ) throws Exception
    {
        Field field = target.getClass().getDeclaredField( name );
        field.setAccessible( true );
        field.set( target, value );
    }

}
