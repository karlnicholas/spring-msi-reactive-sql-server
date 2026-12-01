-- One-time Azure SQL setup for Azure Managed Identity (system-assigned or user-assigned).
-- Connect to the target Azure SQL database as the Microsoft Entra Administrator
-- (a SQL login admin cannot execute FROM EXTERNAL PROVIDER) and replace
-- <managed-identity-name> with:
--   - the Azure resource name (Container App, App Service, VM, or ACI) for system-assigned MI, or
--   - the User-Assigned Managed Identity resource name for user-assigned MI.

IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = N'<managed-identity-name>')
BEGIN
    CREATE USER [<managed-identity-name>] FROM EXTERNAL PROVIDER;
END
GO

IF IS_ROLEMEMBER(N'db_owner', N'<managed-identity-name>') <> 1
BEGIN
    ALTER ROLE db_owner ADD MEMBER [<managed-identity-name>];
END
GO

-- Optional: the application also creates dbo.demoreactive on startup when app.schema.init=true.
IF OBJECT_ID(N'dbo.demoreactive', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.demoreactive (
        id INT IDENTITY(1, 1) NOT NULL CONSTRAINT pk_demoreactive PRIMARY KEY,
        note VARCHAR(255) NOT NULL
    );
END
GO
